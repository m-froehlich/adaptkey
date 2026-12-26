# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-696 (Dictionary Gaps): fills the gaps gap_check.py found, for every language but German (de/gap_words_d696.py). From dictionaries/:
#
#   python gap_check.py <code> <dumps folder>
#   python gap_fill.py <code> select     writes <code>/gap_words.tsv: word, frequency, categories, base form, evidence
#   python gap_fill.py <code> apply      adds these rows to dict.tsv, then build_forms.py and repair_links.py
#
# The second step only needs the committed list, so the round can be repeated without the dumps of the first one. Rows that exist stay as they are;
# where a new word would cost an old one its base form, the new one gets no link.
#
# Evidence for a word:
#   source     the sources know it ("uninflected", "limit" and "above" of gap_check.py)
#   rule       no source has it, but it follows from a known base form by an ending at least RULE_SUPPORT base forms have and at least
#              RULE_SHARE of those with the same ending: Lithuanian "sužinojau" from "sužinoti". Not if the source prints the whole table of
#              the base form: then it would have the word
#   family     as "rule", but the base form is in no source either: it must occur itself, and so must FAMILY further forms the rules give it
#   compound   both parts are words of the dictionary ("compounds" in GUESSED): Norwegian "videoovervåking"
#   siblings   at least SIBLINGS inflected forms of it are in the dictionary already: Danish "serie" beside "serier, serien, seriens"
#   corpus     languages with a thin source (OFTEN): at least so common in the texts of wordfreq, made of letter sequences typical of the
#              language and not of English or of names, and a relative (the same first STEM letters) is in the dictionary. Category OTHER.
# Left out: names, coarse and outdated words, capitals, short words (they mostly hide a slip), words one slip away from one that is SLIP times as
# common, and those that only lack an accent or have a wrong one (ACCENT times rarer than the right spelling). `<code>/gap_decisions.tsv` (word, "keep" or "drop", reason) overrules this.

import json
import math
import re
import subprocess
import sys
import unicodedata
from collections import Counter, defaultdict

import calibrate
import confusables_scan
import quality_gate
import repair_links
import second_sources
import word_forms
from extract_forms import load_config
from language_round import FULL_PARADIGM, MIN_NEW, ORDER, TAGS

KINDS = {"noun": "N", "verb": "V", "adj": "ADJ", "prep": "PREP", "postp": "PREP", "word": None}
RULE_SUPPORT, RULE_SHARE, SIBLINGS, FAMILY, SLIP, UNSURE_SLIP, ACCENT, SHORT = 20, 0.4, 3, 4, 2000, 100, 20, 4
# Here words of the second kind were mostly typed without accents (Polish) or inflected names (Finnish).
NO_FAMILY = {"pl", "fi"}
# Letters of a neighbour language.
STRANGE = {"ru": "іїєґ", "uk": "ыэъё"}
# Texts in the first language contain much of the second one: a word no source has is not taken if the other dictionary knows it.
MIXED = {"uk": "ru", "sk": "cs", "bs": "sr", "tl": "en", "az": "tr"}
# "Not" as part of the verb.
NEGATED = {"lt": ("nebe", "ne", "tebe", "be"), "lv": ("ne",), "sk": ("ne",), "cs": ("ne",)}
# What unlisted words are tried with. Romance and other languages whose sources are rich get none: there an unlisted word is a slip or a name.
GUESSED = {"lt": "rule", "sk": "rule", "uk": "rule", "lv": "rule", "tl": "rule", "et": "rule compound", "cs": "rule", "pl": "rule", "ru": "rule", "sw": "rule",
           "az": "rule", "tr": "rule", "fi": "rule", "hu": "rule", "el": "rule", "da": "rule compound siblings", "nb": "rule compound siblings",
           "sv": "rule compound siblings", "nl": "compound", "id": "rule", "hr": "rule", "bs": "rule", "sr": "rule"}
# Occurrences per billion words from which being common is evidence enough, and the letters one of which the word must have (none: any).
OFTEN = {"lt": (1000, ""), "sk": (1000, ""), "lv": (1000, ""), "tl": (1500, ""), "uk": (300, "єїґі"), "da": (1000, "æøå"), "nb": (1000, "æøå"),
         "sv": (1000, "åäö")}
STEM, TYPICAL = 5, 1.0
JOINTS = {"et": [""], "da": ["", "s", "e"], "nb": ["", "s", "e"], "sv": ["", "s"], "nl": ["", "s", "en", "e"]}
ENDINGS = {"da": ["en", "et", "er", "ne", "s", "erne", "ens", "ets", "n", "r", "rne", "t", "e", "ens"],
           "nb": ["en", "et", "er", "ene", "a", "s", "n", "r", "ne", "t", "e"], "sv": ["en", "et", "er", "erna", "ar", "arna", "or", "orna", "n", "t", "s", "na", "a", "ens", "ets"]}
FOREIGN = ("de", "fr", "es", "it", "nl", "pt")


def read(path):
    return [line.split("\t") for line in path.read_text(encoding="utf-8").split("\n") if line]


def decisions(code):
    path = word_forms.BASE / code / "gap_decisions.tsv"
    return {row[0]: row[1:] for row in read(path) if row[0][0] != "#"} if path.exists() else {}


class Rules:
    """The endings of a language, learned from the paradigms of its sources."""

    def __init__(self, code):
        self.lemmas, self.complete = defaultdict(set), set()
        for word, kind in read(word_forms.BASE / "dumps" / code / "headwords.tsv"):
            if kind in ("noun", "verb", "adj") and word[:1].islower():
                self.lemmas[KINDS[kind]].add(word)
        support, having = Counter(), Counter()
        for lemma, pos, features, cells in word_forms.read_paradigms(word_forms.BASE / "dumps" / code / "paradigms.tsv"):
            if pos not in ("N", "V", "ADJ") or not lemma[0].islower():
                continue
            self.lemmas[pos].add(lemma)
            if len(cells) >= FULL_PARADIGM[pos]:
                self.complete.add((lemma, pos))
            endings = set()
            for surface, bundles in cells.items():
                if surface == lemma or all("*" in b for b in bundles) or not surface.isalpha():
                    continue
                shared = 0
                while shared < min(len(lemma), len(surface)) and lemma[shared] == surface[shared]:
                    shared += 1
                # Up to two letters of the common part belong to the rule: they tell the class ("-oti", "-ėti").
                for start in range(shared - 2, shared + 1) if shared >= 3 else ():
                    if lemma[start:] and surface[start:]:
                        endings.add((lemma[start:], surface[start:]))
            for ending in endings:
                support[pos, *ending] += 1
            if len(cells) >= FULL_PARADIGM[pos]:
                for start in range(3, len(lemma)):
                    having[pos, lemma[start:]] += 1
        self.by_ending, self.of_base = defaultdict(list), defaultdict(list)
        for (pos, old, new), count in support.items():
            if count >= RULE_SUPPORT and count >= RULE_SHARE * having[pos, old]:
                self.by_ending[new].append((count, pos, old))
                self.of_base[pos, old].append(new)

    def base_of(self, word, known):
        """(part of speech, base form) of the best rule that leads to a known base form, or None."""
        best = None
        for at in range(1, len(word) - 1):
            for count, pos, old in self.by_ending.get(word[at:], ()):
                lemma = word[:at] + old
                if lemma != word and (lemma, pos) not in self.complete and (lemma in self.lemmas[pos] or known(lemma, pos)) and (not best or count > best[0]):
                    best = count, pos, lemma
        return best and best[1:]


    def family_of(self, word, occurs):
        """The same for a base form no source has; the most supported one wins."""
        best = None
        for at in range(1, len(word) - 1):
            for _, pos, old in self.by_ending.get(word[at:], ()):
                lemma = word[:at] + old
                if lemma == word or not occurs(lemma) or len(lemma) < 4:
                    continue
                forms = {lemma[:start] + new for start in range(1, len(lemma) - 1) for new in self.of_base.get((pos, lemma[start:]), ())}
                support = sum(map(occurs, forms - {word, lemma}))
                if support >= FAMILY and support >= len(forms) / 4 and (not best or support > best[0]):
                    best = support, pos, lemma
        return best and best[1:]


class Letters:
    """How typical the letter sequences of a word are: average log odds of its groups of three, own dictionary against English and names."""

    def __init__(self, own, other):
        self.counts = [Counter(), Counter()]
        for words, counts in zip((own, other), self.counts):
            for word in words:
                counts.update(self.groups(word))
        self.totals = [sum(counts.values()) for counts in self.counts]

    @staticmethod
    def groups(word):
        text = f"^{word}$"
        return [text[i:i + 3] for i in range(len(text) - 2)]

    def odds(self, word):
        groups = self.groups(word)
        return sum(math.log((self.counts[0][g] + 0.5) / self.totals[0] / ((self.counts[1][g] + 0.5) / self.totals[1])) for g in groups) / len(groups)


def one_script(word):
    return len({unicodedata.name(ch).split()[0] for ch in word}) == 1


def neighbours(word, letters):
    for i in range(1, len(word)):
        yield word[:i] + word[i + 1:]
        if i + 1 < len(word):
            yield word[:i] + word[i + 1] + word[i] + word[i + 2:]
        for letter in letters:
            yield word[:i] + letter + word[i:]
            yield word[:i] + letter + word[i + 1:]


def has_siblings(word, stock, code):
    """Not for a stem: Swedish "kvinn" has "kvinnan" and "kvinnor", but the word is "kvinna"."""
    return sum(word + ending in stock for ending in ENDINGS[code]) >= SIBLINGS and not any(word + ending in stock for ending in "aeu")


def compound(word, stock, joints, floor):
    for at in range(len(word) - 4, 3, -1):
        head = stock.get(word[at:])
        if not head or int(head[1]) < floor or head[2] in ("OTHER", "PROPER_NOUN", "PREPOSITION"):
            continue
        for joint in joints:
            first = word[:at]
            if joint and not first.endswith(joint):
                continue
            part = stock.get(first[:len(first) - len(joint)] if joint else first)
            if part and len(part[0]) >= 4 and int(part[1]) >= floor and part[2] not in ("PROPER_NOUN", "PREPOSITION"):
                return head
    return None


def select(code):
    path = word_forms.dictionary_path(code)
    rows = read(path)
    options = load_config(code).get("calibrate", {})
    calibrate.to_latin = options.get("latin", False)
    stock = {word_forms.lower(row[0]): row for row in rows}
    limits = second_sources.wordfreq(calibrate.ARCHIVE, options.get("wordfreq", code)) if options.get("wordfreq", code) else None
    english = second_sources.wordfreq(calibrate.ARCHIVE, "en")
    checked = word_forms.BASE / "dumps" / "gap_check"
    found = read(checked / f"{code}.tsv")
    coarse = {word for word in (checked / f"{code}.coarse.txt").read_text(encoding="utf-8").split("\n") if word}
    coarse_stems = tuple(word[:-2] for word in coarse if len(word) > 6)
    result = word_forms.BASE / "dumps" / "gap_check" / f"{code}.json"
    measured = json.loads(result.read_text(encoding="utf-8"))
    factor = MIN_NEW / measured["limit"]
    others = [second_sources.wordfreq(calibrate.ARCHIVE, name) for name in FOREIGN] if code == "en" else []
    names = names_of(checked) if code != "en" else set()
    # All three compared in Latin letters.
    calibrate.to_latin = True
    sisters = [{calibrate.key(word_forms.lower(row[0])) for row in read(word_forms.dictionary_path(c))} for c in ("hr", "bs", "sr") if c != code] \
        if code in ("hr", "bs", "sr") else []
    in_latin = {low: calibrate.key(low) for _, low, _, _ in found} if sisters else {}
    calibrate.to_latin = options.get("latin", False)
    mixed = {word_forms.lower(row[0]) for row in read(word_forms.dictionary_path(MIXED[code]))} if code in MIXED else set()
    often, needed = OFTEN.get(code, (None, ""))
    if often:
        typical = Letters((low for low, row in list(stock.items())[:60000] if row[2] != "PROPER_NOUN"),
                          list(second_sources.wordfreq(calibrate.ARCHIVE, "en"))[:40000] + sorted(names))
        stems = Counter(low[:STEM] for low in stock)
    letters = {ch for word in list(stock)[:20000] for ch in word if ch.isalpha()}
    plain, alike = defaultdict(int), defaultdict(int)
    for low, row in stock.items():
        folded = fold(low)
        alike[folded] = max(alike[folded], int(row[1]))
        if folded != low:
            plain[folded] = max(plain[folded], int(row[1]))
    sounds = defaultdict(int)
    for low, row in stock.items() if code == "es" else ():
        sounds[sound(low)] = max(sounds[sound(low)], int(row[1]))
    decided = decisions(code)
    guessed = GUESSED.get(code, "").split()
    rules = Rules(code) if "rule" in guessed else None
    left, chosen = Counter(), {}

    def known(lemma, pos):
        row = stock.get(lemma)
        # The tag NOUN alone says little: many forms were given it when the dictionaries were built.
        return bool(row and pos != "N" and TAGS[pos].split(",")[0] in row[2].split(","))

    def occurs(word):
        return word in stock or limits.get(calibrate.key(word), 0) > 0 if limits else word in stock

    for group, word, count, kinds in found:
        count, kinds = int(count), kinds.split()
        low = word_forms.lower(word)
        verdict = decided.get(word, [""])[0]
        if verdict == "drop" or verdict != "keep" and group in ("name", "coarse", "old"):
            left[group if verdict != "drop" else "decided"] += 1
            continue
        frequency = max(2, round(count * factor))
        if measured["sentences"]:
            # Seen once in a few thousand sentences says that a word exists, not how common it is.
            seen = round(count * measured["sentences"] / 1e9)
            frequency = max(MIN_NEW, round(frequency * (seen - 1) / seen))
        if verdict == "keep" and word[0].isupper():
            chosen[low] = [word, frequency, "PROPER_NOUN", "", "source"]
            continue
        base, evidence, tags = None, "source", {tag for kind in kinds if kind not in ("name", "old", "coarse")
                                                for tag in (TAGS[KINDS[kind]] if KINDS.get(kind) else "OTHER").split(",")}
        if verdict != "keep":
            reason = None
            if word in quality_gate.MARKUP_ARTEFACTS or code == "en" and word in quality_gate.KNOWN_ARTEFACTS:
                # Taken out on purpose in earlier rounds.
                reason = "removed before"
            elif not word.islower() or not word.isalpha():
                reason = "capital"
            elif any(in_latin.get(word) in sister or in_latin.get(low) in sister for sister in sisters):
                reason = "sister language"
            elif len(word) < SHORT or len(word) == SHORT and group not in ("uninflected",) and frequency < MIN_NEW:
                reason = "short"
            elif sounds and sounds.get(sound(low), 0) >= 5 * frequency:
                reason = "misspelt"
            elif plain.get(low, 0) >= 5 * frequency or alike.get(fold(low), 0) >= ACCENT * frequency:
                reason = "accent"
            elif "siblings" in guessed and group == "unknown" and has_siblings(low, stock, code) and low not in names:
                pass
            elif code == "en" and any(other.get(low, 0) > 20 * count for other in others) or code != "en" and english.get(low, 0) > (3 * count if group != "unknown" else count):
                reason = "foreign"
            elif coarse_stems and low.startswith(coarse_stems):
                reason = "coarse"
            elif kinds == ["word"] and (low in names or english.get(low, 0) > count):
                reason = "foreign"
            elif set(low) & set(STRANGE.get(code, "")):
                reason = "foreign"
            elif not one_script(low):
                reason = "two scripts"
            elif len(set(low)) == 1 or any(ch * 3 in low for ch in low):
                reason = "drawn out"
            if not reason and group == "unknown":
                if not guessed or low in names or low in mixed or measured["sentences"] and seen < 2:
                    reason = "unknown"
                else:
                    hit = rules.base_of(low, known) if rules else None
                    positive = next((low[len(no):] for no in NEGATED.get(code, ()) if low.startswith(no) and known(low[len(no):], "V") and len(low) > len(no) + 3), None)
                    if not hit and positive and positive not in coarse:
                        hit = "V", ""
                    if not hit and rules and code not in NO_FAMILY:
                        family = rules.family_of(low, occurs)
                        if family and family[1] not in names | coarse and english.get(family[1], 0) <= 3 * max(count, limits.get(family[1], 0) if limits else 0):
                            base, evidence, tags = family[1], "family", set(TAGS[family[0]].split(","))
                            hit = "", ""
                    if evidence == "family":
                        pass
                    elif hit and hit[1] not in coarse:
                        base, evidence, tags = hit[1], "rule", set(TAGS[hit[0]].split(","))
                    elif "siblings" in guessed and has_siblings(low, stock, code):
                        evidence, tags = "siblings", {"NOUN", "OTHER"}
                    elif "compound" in guessed:
                        head = compound(low, stock, JOINTS[code], 20)
                        if head:
                            evidence, tags = "compound", set(head[2].split(","))
                        else:
                            reason = "unknown"
                    else:
                        reason = "unknown"
                    if reason and often and count >= often and (not needed or set(low) & set(needed)) and typical.odds(low) >= TYPICAL \
                            and stems[low[:STEM]] and not any(low[:-n] in names or english.get(low[:-n], 0) > 3 * count for n in (1, 2, 3)):
                        reason, evidence, tags = None, "corpus", {"OTHER"}
            if not reason and evidence != "source" and code == "ru" and re.search("(?<!ог|ег|ал|ил|ел|ул|ол|ыл|ял|ёл)о$", low):
                # "ракетно-космический" was cut in two.
                reason = "part of a word"
            if not reason:
                rival = max((int(stock[other][1]) for other in neighbours(low, letters) if other in stock and other != low), default=0)
                if rival >= (SLIP if evidence == "source" else UNSURE_SLIP) * frequency:
                    reason = "slip"
            if reason:
                left[reason] += 1
                continue
        chosen[low] = [word, frequency, ",".join(tag for tag in ORDER if tag in tags) or "OTHER", base or "", evidence]
    safe(chosen, stock, options, left)
    listed = sorted(chosen.values(), key=lambda row: (-row[1], row[0]))
    word_forms.save(word_forms.BASE / code / "gap_words.tsv", "".join("\t".join(map(str, row)) + "\n" for row in listed))
    print(f"{code}: {len(listed)} words {dict(Counter(row[4] for row in listed))}, left out {dict(left)}")


# Letters Unicode does not take apart.
BASIC = str.maketrans({"ł": "l", "ø": "o", "đ": "d", "ı": "i", "ə": "e", "œ": "oe", "æ": "ae", "ß": "ss"})


def fold(word):
    return "".join(ch for ch in unicodedata.normalize("NFD", word.translate(BASIC)) if not unicodedata.combining(ch))


def sound(word):
    """How a Spanish word sounds in most of its countries: "huviera" is a slip for "hubiera", "esperiencia" for "experiencia"."""
    plain = fold(word.replace("ñ", "ny"))
    for old, new in (("qu", "k"), ("ce", "se"), ("ci", "si"), ("ss", "s"), ("ll", "y"), ("ch", "C"), ("h", ""), ("v", "b"), ("z", "s"), ("x", "s"), ("gü", "w"),
                     ("ge", "je"), ("gi", "ji"), ("c", "k")):
        plain = plain.replace(old, new)
    return plain


def names_of(folder):
    path = folder / "names.txt"
    return set(path.read_text(encoding="utf-8").split("\n")) if path.exists() else set()


def safe(chosen, stock, options, left):
    """D-586's rule: a word on neighbouring keys of a much more common one is raised to 1/75 of it, or left out if that made it look common."""
    adjacency = confusables_scan.build_adjacency(confusables_scan.ROW_LAYOUTS[options.get("layout", "qwerty")])
    for low, row in list(chosen.items()):
        rivals = (low[:i] + other + low[i + 1:] for i, ch in enumerate(low) for other in adjacency.get(ch, ()))
        frequent = max((int(stock[rival][1]) for rival in rivals if rival in stock), default=0)
        floor = math.ceil(frequent / calibrate.SAFE_RATIO)
        if floor > row[1]:
            if floor > max(60, 5 * row[1]):
                left["slip"] += 1
                del chosen[low]
            else:
                row[1] = floor


def links_repaired(code, rows, old, new):
    """
    The links as repair_links.py wants them, without harm to the old rows: a row others are linked to keeps no link of its own, so a rare new
    word could take it from a common one, and a new base form could claim a common word ("verscheiden" and "verschieden"). Both become an
    exception in forms_exceptions.tsv.
    """
    folder = word_forms.dictionary_path(code).parent if code != "en" else word_forms.BASE / "en"
    path = folder / "forms_exceptions.tsv"
    forms = word_forms.read(word_forms.dictionary_path(code).with_name("forms.tsv"))
    config = load_config(code)
    if not config.get("repair_links", True):
        after = repair_links.repaired(rows, forms, config, set())
        targets = {word_forms.lower(row[3]) for row in rows if len(row) > 3}
        wanted = {word_forms.lower(row[0]): row[3] for row in after if len(row) > 3 and word_forms.lower(row[0]) in new and row[0] not in targets}
        linked = {word_forms.lower(row[0]) for row in rows if len(row) > 3} | set(wanted)
        return [row if word_forms.lower(row[0]) not in wanted or word_forms.lower(wanted[word_forms.lower(row[0])]) in linked else row[:3] + [wanted[word_forms.lower(row[0])]]
                for row in rows]
    count = {word_forms.lower(row[0]): int(row[1]) for row in rows}
    notes = []
    for _ in range(8):
        after = repair_links.repaired(rows, forms, config, word_forms.exceptions(path))
        by_target = defaultdict(list)
        for row in after:
            if len(row) > 3:
                by_target[word_forms.lower(row[3])].append(row[0])
        fresh = []
        for row in after:
            low = word_forms.lower(row[0])
            before, now = old.get(low, ""), row[3] if len(row) > 3 else ""
            if low in new or before == now:
                continue
            if before and not now and by_target[low]:
                fresh += [(word, old.get(word_forms.lower(word), ""), f'keeps "{row[0]}" linked to "{before}" (D-696)') for word in by_target[low]
                          if old.get(word_forms.lower(word), "") != row[0]]
            elif before and (not now or word_forms.lower(now) in new and count[word_forms.lower(now)] * 50 < count[low]):
                fresh.append((row[0], before, "as before (D-696)"))
            elif not before and word_forms.lower(now) in new and count[word_forms.lower(now)] * 50 < count[low]:
                fresh.append((row[0], "", f'far more common than "{now}" (D-696)'))
        if not fresh:
            break
        notes += fresh
        held = {word: lemma for word, lemma, _ in fresh}
        rows = [row[:3] + ([held[row[0]]] if held[row[0]] else []) if row[0] in held else row for row in rows]
        text = path.read_text(encoding="utf-8") if path.exists() else "# Words whose lemma link deliberately deviates from forms.tsv (word, lemma or nothing, reason).\n"
        word_forms.save(path, text + "".join("\t".join(note) + "\n" for note in fresh))
    print(f"{code}: {len(notes)} exceptions")
    return after


def apply(code):
    path = word_forms.dictionary_path(code)
    rows = read(path)
    known = {word_forms.lower(row[0]) for row in rows}
    old = {word_forms.lower(row[0]): row[3] if len(row) > 3 else "" for row in rows}
    listed = {word_forms.lower(row[0]): row for row in read(word_forms.BASE / code / "gap_words.tsv") if word_forms.lower(row[0]) not in known}
    if not listed:
        sys.exit(f"{code}: nothing to add")
    everything = known | set(listed)
    linked = {word_forms.lower(lemma) for lemma in old.values() if lemma}
    for low, (word, frequency, tags, base, _) in listed.items():
        # In one step to a base form that is none of another word.
        free = base and base in everything and not old.get(base) and not (base in listed and listed[base][3]) and low not in linked
        rows.append([word, frequency, tags] + ([base] if free else []))
    targets = {word_forms.lower(row[3]) for row in rows if len(row) > 3}
    rows = [row[:3] if len(row) > 3 and word_forms.lower(row[0]) in targets and word_forms.lower(row[0]) in listed else row for row in rows]
    rows.sort(key=lambda row: -int(row[1]))
    word_forms.save(path, "\n".join("\t".join(row) for row in rows) + "\n")
    result = subprocess.run([sys.executable, "build_forms.py", code], capture_output=True, text=True, encoding="utf-8", cwd=word_forms.BASE)
    if result.returncode:
        sys.exit(result.stdout + result.stderr)
    print(result.stdout.strip().split("\n")[-1])
    rows = links_repaired(code, rows, old, set(listed))
    word_forms.save(path, "\n".join("\t".join(row) for row in rows) + "\n")
    changed = [f"{row[0]}<{old[word_forms.lower(row[0])]}>{row[3] if len(row) > 3 else ''}" for row in rows
               if word_forms.lower(row[0]) in old and old[word_forms.lower(row[0])] != (row[3] if len(row) > 3 else "")]
    print(f"{code}: {len(listed)} rows added, {len(rows)} now; {len(changed)} old links differ: {' '.join(changed[:40])}")


if __name__ == "__main__":
    if len(sys.argv) != 3 or sys.argv[2] not in ("select", "apply"):
        sys.exit("usage: python gap_fill.py <code> select | apply")
    (select if sys.argv[2] == "select" else apply)(sys.argv[1])
