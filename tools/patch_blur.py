import os
B = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "java", "com", "createrf", "client")
for name in ("TunerScreen.java", "RadioScreen.java"):
    p = os.path.join(B, name)
    s = open(p, encoding="utf-8").read()
    s = s.replace("    public void render(GuiGraphics g, int mx, int my, float pt) {\n        renderBackground(g, mx, my, pt);",
                  "    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {\n"
                  "        // Screen.render() already calls renderBackground(); drawing the panel here (after the blur) keeps text crisp.\n"
                  "        super.renderBackground(g, mx, my, pt);")
    s = s.replace("        super.render(g, mx, my, pt);\n    }", "    }")
    open(p, "w", encoding="utf-8").write(s)
    print(name, "renderBackground" in s, s.count("super.render("))
