import os
p = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "java", "com", "createrf", "nodes", "NodeGraph.java")
s = open(p, encoding="utf-8").read()
s = s.replace("""        if (raw == null) raw = "";
        raw = raw.trim();
        switch (t) {""", """        if (raw == null) raw = "";
        if (t != PinType.TEXT && t != PinType.ANY) raw = raw.trim();
        switch (t) {""")
open(p, "w", encoding="utf-8").write(s)
print("ok")
