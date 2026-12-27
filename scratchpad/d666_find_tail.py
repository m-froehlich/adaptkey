import sys
sys.stdout.reconfigure(encoding='utf-8', errors='replace')
raw = open(r'doc/books/AdaptKey-Progress.md', 'rb').read()
i = raw.find('Geräteläufe: Plan §7'.encode('utf-8'))
print('at', i)
print(raw[i:i + 700].decode('utf-8'))
