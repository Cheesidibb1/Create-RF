import os
here = os.path.dirname(os.path.abspath(__file__))
p = os.path.join(here, "gen_assets.py")
s = open(p, encoding="utf-8").read()
marker = 'js(os.path.join(A, "lang", "en_us.json"), lang)'
add = '''
# ---- ponder text, parsed from RfScenes.java so the Java file stays the single source of truth
import re
scenes_src = open(os.path.join(ROOT, "java", "com", "createrf", "compat", "ponder", "RfScenes.java"), encoding="utf-8").read()
lit = r'"((?:[^"\\\\]|\\\\.)*)"'
for m in re.finditer(r"public static void \\w+\\(SceneBuilder scene, SceneBuildingUtil util\\) \\{(.*?)\\n    \\}\\n", scenes_src, re.S):
    body = m.group(1)
    t = re.search(r'scene\\.title\\("([^"]+)",\\s*' + lit + r"\\)", body)
    sid, title = t.group(1), t.group(2)
    lang[f"createrf.ponder.{sid}.header"] = title
    for i, tx_ in enumerate(re.findall(r"\\.text\\(" + lit + r"\\)", body), start=1):
        lang[f"createrf.ponder.{sid}.text_{i}"] = tx_
lang["createrf.ponder.tag.radio_frequency"] = "Radio Frequency"
lang["createrf.ponder.tag.radio_frequency.description"] = "Radios, antennas and instruments that simulate real radio propagation"
'''
if "ponder text, parsed" not in s:
    s = s.replace(marker, add + marker, 1)
open(p, "w", encoding="utf-8").write(s)
print("ok")
