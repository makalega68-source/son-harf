"""Provide the full canonical word fixture to isolated PostgreSQL; never connect to live DB."""
from pathlib import Path
import re
import sys

ROOT=Path(__file__).resolve().parents[1]
print("create temporary table qa_kt77_words(language text,word text,signature text,primary key(language,word)) on commit drop;")
print("copy qa_kt77_words(language,word,signature) from stdin;")
for lang in ('tr','en'):
    alphabet=r'[a-zçğıöşü]+' if lang=='tr' else r'[a-z]+'
    words={w for w in (ROOT/f'app/src/main/assets/dictionary/{lang}.txt').read_text().splitlines()
           if 3<=len(w)<=7 and re.fullmatch(alphabet,w)}
    for word in sorted(words):
        print(lang,word,''.join(sorted(word)),sep='\t')
print(r'\.')
