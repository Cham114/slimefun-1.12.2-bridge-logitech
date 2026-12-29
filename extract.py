"""Developer-only extraction, run with Python 3.8+ from any directory; no server dependency."""
from pathlib import Path
import re
import sys
import zipfile

ROOT = Path(__file__).resolve().parent
WORK = ROOT.parents[2]
IDS = ['MATL114', 'LBOOLIZER', 'LENGINE', 'LFIELD', 'LMOTOR', 'LSCHEDULER', 'LIOPORT', 'LCRAFT', 'WORLD_FEAT', 'NETHER_FEAT', 'END_FEAT']
MATERIALS = ['SKULL_ITEM', 'LEVER', 'MAGENTA_GLAZED_TERRACOTTA', 'NETHER_STAR', 'GOLD_INGOT', 'COMPASS', 'REDSTONE_COMPARATOR', 'QUARTZ', 'GRASS', 'NETHER_BRICK_ITEM', 'CHORUS_FRUIT']


IDS[:0] = ['LVOID_GENERATOR', 'LDIGITIZER']
MATERIALS[:0] = ['OBSIDIAN', 'DAYLIGHT_DETECTOR']


def convert(text, lang):
    result = ['# AddSlimefunItems (51ee3a5): id | name | legacy icon | amount | grid (6 columns, - = air)']
    for key, mat in zip(IDS, MATERIALS):
        item_class = 'TestGenerator' if key == 'LVOID_GENERATOR' else 'MaterialItem'
        row = next(row for row in text.splitlines() if ' ' + key + ' = new ' + item_class + '(' in row)
        name = re.search(r'^    ' + key + r''':\s+Name: ['"]([^'"]+)''', lang, re.M).group(1)
        parts = re.split(r'\)(?:, null|, 2333, 180, 1000, 1145)?\)\.register\(\)', row.split('AddSlimefunItems.recipe(', 1)[1], 1)[0]
        parts = re.sub(r'AddSlimefunItems.setC\(\(ItemStack\)AddItem\.(\w+), (\d+)\)', r'\2@\1', parts)
        parts = parts.replace('AddItem.', '@').replace('"', '').replace('null', '-').split(', ')
        assert len(parts) in [24, 36] and all(re.fullmatch(r'[0-9]*@?[A-Z0-9_]+|-', part) for part in parts), (key, parts)
        out = re.search(r'setOutput\(AddSlimefunItems.setC\(\(ItemStack\)AddItem\.\w+, (\d+)\)', row)
        result.append('|'.join([key, name, mat, out[1] if out else '1', ' '.join(parts)]))
    return '\n'.join(result) + '\n'


if __name__ == '__main__':
    jar = next(WORK.glob('1.21.11*/*/server/plugins/*LogiTech*51ee3a5*.jar'))
    # Pass AddSlimefunItems.java from CFR 0.152. Never write into the original pack.
    java = Path(sys.argv[1]).read_text(encoding='utf8')
    with zipfile.ZipFile(jar) as source:
        data = convert(java, source.read('language.yml').decode('utf8'))
    if '--check' in sys.argv:
        actual = (ROOT / 'src/main/resources/bench.txt').read_text(encoding='utf8')
        for exp, found in zip(data.splitlines(), actual.splitlines()):
            if exp != found:
                print('Expected:', exp, '\nFound:', found)
        assert actual == data
        print('OK:', len(IDS), 'recipes')
    else:
        print(data, end='')
