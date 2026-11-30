import io, subprocess

# what endings does HEAD~1 (pre-round) use for the provider?
old = subprocess.run(['git', 'show', 'HEAD~1:app/src/main/kotlin/de/froehlichmedia/adaptkey/dictionary/DictionarySuggestionProvider.kt'],
                     capture_output=True).stdout
print('HEAD~1 CRLF count:', old.count(b'\r\n'), 'LF count:', old.count(b'\n'))

cur = io.open('app/src/main/kotlin/de/froehlichmedia/adaptkey/dictionary/DictionarySuggestionProvider.kt',
              encoding='utf-8', newline='').read()
print('current CRLF count:', cur.count('\r\n'), 'LF count:', cur.count('\n'))

# also check the other touched files' conventions in HEAD~1
for p in ['app/src/test/kotlin/de/froehlichmedia/adaptkey/dictionary/DictionarySuggestionProviderTest.kt',
          'app/src/test/kotlin/de/froehlichmedia/adaptkey/dictionary/GermanChatEvaluationTest.kt',
          'app/src/test/resources/german_chat_golden_set.tsv',
          'doc/plan/dictionary-quality-next-level.md',
          'doc/books/AdaptKey-History.md',
          'doc/books/AdaptKey-Progress.md']:
    b = subprocess.run(['git', 'show', 'HEAD~1:' + p], capture_output=True).stdout
    c = io.open(p, encoding='utf-8', newline='').read()
    print(p.split('/')[-1], '| HEAD~1 CRLF:', b.count(b'\r\n'), '| now CRLF:', c.count('\r\n'))
