#!/usr/bin/env python3
"""
Writes 1.7.10 language files (assets/<ns>/lang/<ll_CC>.lang, key=value) from upstream's JSON ones
(assets/<ns>/lang/<ll_cc>.json). Line breaks inside values become the two characters \\n, which
dev.ftb.mods.ftblibrary.modern.locale.Language turns back into line breaks.
Keys in lang/extra/<ll_cc>.json are added (modern vanilla keys that 1.7.10's language files lack, used by the
ported code); the extra folder itself is not converted.
Usage: python3 scripts/convert_lang.py <resources dir>   (default: src/main/resources)
"""
import json
import os
import sys

root = sys.argv[1] if len(sys.argv) > 1 else 'src/main/resources'
for dirpath, _, files in os.walk(root):
    if os.path.basename(dirpath) != 'lang':
        continue
    for name in files:
        if not name.endswith('.json'):
            continue
        lang, region = name[:-5].split('_', 1)
        with open(os.path.join(dirpath, name), encoding='utf-8') as f:
            data = json.load(f)
        extra = os.path.join(dirpath, 'extra', name)
        if os.path.exists(extra):
            with open(extra, encoding='utf-8') as f:
                for k, v in json.load(f).items():
                    data.setdefault(k, v)
        out = os.path.join(dirpath, f'{lang}_{region.upper()}.lang')
        with open(out, 'w', encoding='utf-8', newline='\n') as f:
            f.write('# Generated from %s by scripts/convert_lang.py: edit the JSON file.\n' % name)
            for key, value in data.items():
                if not isinstance(value, str):
                    continue
                f.write(f"{key}={value.replace(chr(13), '').replace(chr(10), chr(92) + 'n')}\n")
        print('wrote', out, len(data), 'keys')
