import io

p = 'doc/books/AdaptKey-History.md'
t = io.open(p, encoding='utf-8').read()
i = t.find('## §604')
assert i != -1
entry = io.open('scratchpad/d590_history_604.md', encoding='utf-8').read().rstrip('\n') + '\n'
t = t[:i] + entry
io.open(p, 'w', encoding='utf-8', newline='').write(t)
print('History §604 replaced; tail:')
print(t[-160:])
