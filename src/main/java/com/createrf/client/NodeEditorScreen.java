package com.createrf.client;

import com.createrf.nodes.NodeExamples;
import com.createrf.nodes.NodeGraph;
import com.createrf.nodes.NodeGraph.Node;
import com.createrf.nodes.NodeType;
import com.createrf.nodes.NodeTypes;
import com.createrf.nodes.PinType;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Visual programming for CC: Tweaked. Drag nodes from the palette, wire white flow pins left to right and coloured
 * data pins between them, and the Lua program updates live on the right. Copy it and paste into a computer's editor
 * (Ctrl+V), or save it under the game folder.
 */
public class NodeEditorScreen extends Screen {
    private static NodeGraph lastGraph = new NodeGraph();
    private static String lastName = "program";
    private static int lastExample = 0;

    private static final int PAL_W = 120, CODE_W = 260, TOP = 26;
    private static final int NODE_W = 172, HEAD = 12, ROW = 12;

    private NodeGraph graph = lastGraph;
    private double panX = 12, panY = 8;
    private double zoom = 1.0;
    private int palScroll, codeScroll;
    private String code = "";
    private List<String> codeLines = List.of();
    private boolean dirty = true;
    private static boolean showCode = true;
    private String oneLine = "";
    private String status = "";

    private Node dragNode;
    private double dragDX, dragDY;
    private boolean panning;
    private Node linkNode;
    private int linkPin;
    private double mouseX, mouseY;

    private Node editNode;
    private int editPin;
    private EditBox editBox, nameBox;
    private final List<Object> palette = new ArrayList<>();
    private int spawn;

    public NodeEditorScreen() {
        super(Component.translatable("screen.createrf.nodes"));
    }

    // ---- setup --------------------------------------------------------------------------------------------------

    @Override
    protected void init() {
        palette.clear();
        String cat = "";
        for (NodeType t : NodeTypes.all()) {
            if (!t.category.equals(cat)) {
                cat = t.category;
                palette.add(cat);
            }
            palette.add(t);
        }
        int x = PAL_W + 4;
        nameBox = new EditBox(font, x, 3, 90, 18, Component.literal("name"));
        nameBox.setMaxLength(32);
        nameBox.setValue(lastName);
        addRenderableWidget(nameBox);
        x += 94;
        x = button("Send to PC", x, 70, b -> copyLua());
        x = button("Lua Panel", x, 62, b -> showCode = !showCode);
        x = button("Save", x, 40, b -> save());
        x = button("Load", x, 40, b -> load());
        x = button("Example", x, 52, b -> example());
        button("Clear", x, 40, b -> {
            graph = lastGraph = new NodeGraph();
            dirty = true;
            status = "Cleared";
        });
        editBox = new EditBox(font, 0, 0, 100, 12, Component.literal("value"));
        editBox.setBordered(true);
        editBox.setVisible(false);
        editBox.setMaxLength(200);
        addRenderableWidget(editBox);
    }

    private int button(String label, int x, int w, Button.OnPress press) {
        addRenderableWidget(Button.builder(Component.literal(label), press).bounds(x, 3, w, 18).build());
        return x + w + 3;
    }

    private Path dir() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("createrf").resolve("nodes");
    }

    private String safeName() {
        String n = nameBox.getValue().replaceAll("[^A-Za-z0-9_\\-]", "_");
        return n.isEmpty() ? "program" : n;
    }

    private void copyLua() {
        String full = code.length() > 30000 ? code.substring(0, 30000) : code;
        net.neoforged.neoforge.network.PacketDistributor.sendToServer(new com.createrf.net.RfPackets.UploadProgram(safeName(), full));
        String stub = "load(peripheral.find(\"rf_radio\").getProgram(\"" + safeName() + "\"))()";
        Minecraft.getInstance().keyboardHandler.setClipboard(stub);
        status = "Sent. Stub copied: on a CC computer run edit " + safeName() + ", Ctrl+V, save, then run it. Press Send again after changes.";
    }

    private void save() {
        try {
            Files.createDirectories(dir());
            Files.writeString(dir().resolve(safeName() + ".json"), new GsonBuilder().setPrettyPrinting().create().toJson(graph.toJson()), StandardCharsets.UTF_8);
            Files.writeString(dir().resolve(safeName() + ".lua"), code, StandardCharsets.UTF_8);
            status = "Saved to createrf/nodes/" + safeName() + ".json and .lua";
        } catch (IOException e) {
            status = "Save failed: " + e.getMessage();
        }
        lastName = nameBox.getValue();
    }

    private void load() {
        try {
            Path p = dir().resolve(safeName() + ".json");
            if (!Files.exists(p)) {
                status = "No saved graph named " + safeName();
                return;
            }
            graph = lastGraph = NodeGraph.fromJson(JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8)).getAsJsonObject());
            dirty = true;
            status = "Loaded " + safeName();
        } catch (Exception e) {
            status = "Load failed: " + e.getMessage();
        }
    }

    private void example() {
        graph = lastGraph = NodeExamples.build(lastExample);
        status = "Example: " + NodeExamples.NAMES[lastExample % NodeExamples.NAMES.length];
        lastExample++;
        panX = 12;
        panY = 8;
        zoom = 1.0;
        dirty = true;
    }

    // ---- geometry -----------------------------------------------------------------------------------------------

    private int cx0() { return PAL_W; }
    private int cx1() { return showCode ? width - CODE_W : width; }
    /** Right and bottom edge of the canvas in unzoomed (node) space. */
    private double lx1() { return cx0() + (cx1() - cx0()) / zoom; }
    private double ly1() { return TOP + (height - TOP) / zoom; }

    private int rows(Node n) {
        return Math.max(n.type.in.size(), n.type.out.size());
    }

    private int nodeH(Node n) {
        return HEAD + rows(n) * ROW + 3;
    }

    private double sx(Node n) { return cx0() + panX + n.x; }
    private double sy(Node n) { return TOP + panY + n.y; }

    private double inX(Node n) { return sx(n); }
    private double outX(Node n) { return sx(n) + NODE_W; }
    private double pinY(Node n, int i) { return sy(n) + HEAD + i * ROW + ROW / 2.0; }

    // ---- rendering ----------------------------------------------------------------------------------------------

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        // one opaque background, then everything custom, then widgets (drawn by Screen.render)
        g.fill(0, 0, width, height, 0xFF0D1218);
        mouseX = mx;
        mouseY = my;
        if (dirty) regenerate();
        drawCanvas(g, mx, my);
        drawPalette(g, mx, my);
        if (showCode) drawCode(g);
        g.fill(0, 0, width, TOP - 1, 0xFF18222C);
        g.fill(0, TOP - 1, width, TOP, 0xFF3AC8FF);
        if (!status.isEmpty()) g.drawString(font, font.plainSubstrByWidth(status, width - PAL_W - 8), PAL_W + 4, height - 11, 0xFF7CE08A, false);
    }

    private void regenerate() {
        code = graph.generate();
        oneLine = graph.generateOneLine();
        codeLines = List.of(code.split("\n", -1));
        dirty = false;
    }

    private void drawCanvas(GuiGraphics g, int mx, int my) {
        g.enableScissor(cx0(), TOP, cx1(), height - 12);
        g.fill(cx0(), TOP, cx1(), height, 0xFF111A22);
        double zmx = cx0() + (mx - cx0()) / zoom, zmy = TOP + (my - TOP) / zoom;
        g.pose().pushPose();
        g.pose().translate(cx0(), TOP, 0);
        g.pose().scale((float) zoom, (float) zoom, 1f);
        g.pose().translate(-cx0(), -TOP, 0);
        int grid = 24;
        int ox = (int) (panX % grid), oy = (int) (panY % grid);
        for (int x = cx0() + ox; x < lx1(); x += grid)
            for (int y = TOP + oy; y < ly1(); y += grid) g.fill(x, y, x + 1, y + 1, 0xFF1F2B36);

        for (NodeGraph.Link l : graph.links) {
            Node a = graph.node(l.fromNode()), b = graph.node(l.toNode());
            if (a == null || b == null) continue;
            PinType t = a.type.out.get(l.fromPin()).type();
            wire(g, outX(a), pinY(a, l.fromPin()), inX(b), pinY(b, l.toPin()), 0xFF000000 | t.color, t == PinType.EXEC);
        }
        if (linkNode != null) {
            PinType t = linkNode.type.out.get(linkPin).type();
            wire(g, outX(linkNode), pinY(linkNode, linkPin), zmx, zmy, 0xFF000000 | t.color, t == PinType.EXEC);
        }
        for (Node n : graph.nodes) drawNode(g, n, mx, my);
        g.pose().popPose();
        g.drawString(font, String.format("zoom %d%%  (scroll)", Math.round(zoom * 100)), cx0() + 4, height - 21, 0xFF4F6678, false);
        g.disableScissor();
        g.renderOutline(cx0(), TOP, cx1() - cx0(), height - TOP, 0xFF26343F);
    }

    private void wire(GuiGraphics g, double x1, double y1, double x2, double y2, int color, boolean exec) {
        double dx = Math.max(40, Math.abs(x2 - x1) / 2);
        int steps = (int) Math.max(16, (Math.abs(x2 - x1) + Math.abs(y2 - y1)) / 3);
        int w = exec ? 2 : 1;
        for (int i = 0; i <= steps; i++) {
            double t = i / (double) steps, u = 1 - t;
            double x = u * u * u * x1 + 3 * u * u * t * (x1 + dx) + 3 * u * t * t * (x2 - dx) + t * t * t * x2;
            double y = u * u * u * y1 + 3 * u * u * t * y1 + 3 * u * t * t * y2 + t * t * t * y2;
            g.fill((int) x, (int) y, (int) x + w, (int) y + w, color);
        }
    }

    private void drawNode(GuiGraphics g, Node n, int mx, int my) {
        int x = (int) sx(n), y = (int) sy(n), h = nodeH(n);
        if (x > lx1() || x + NODE_W < cx0() || y > ly1() || y + h < TOP) return;
        g.fill(x - 1, y - 1, x + NODE_W + 1, y + h + 1, 0xFF05080B);
        g.fill(x, y, x + NODE_W, y + h, 0xFF202C37);
        g.fill(x, y, x + NODE_W, y + HEAD, n.type.color);
        g.drawString(font, n.type.title, x + 4, y + 2, 0xFFFFFFFF, false);
        for (int i = 0; i < n.type.in.size(); i++) {
            NodeType.Pin p = n.type.in.get(i);
            int py = (int) pinY(n, i);
            pin(g, x, py, p.type(), graph.linkTo(n.id, i) != null);
            String label = p.name();
            int col = 0xFFC8D4DE;
            if (p.type().isData() && graph.linkTo(n.id, i) == null) {
                String v = n.value(p);
                label = p.name() + ": " + v;
                col = 0xFF9FB4C4;
            }
            g.drawString(font, font.plainSubstrByWidth(label, i < n.type.out.size() ? NODE_W / 2 + 6 : NODE_W - 12), x + 7, py - 4, col, false);
        }
        for (int i = 0; i < n.type.out.size(); i++) {
            NodeType.Pin p = n.type.out.get(i);
            int py = (int) pinY(n, i);
            pin(g, x + NODE_W, py, p.type(), graph.linkFrom(n.id, i) != null);
            String label = font.plainSubstrByWidth(p.name(), NODE_W / 2 - 14);
            g.drawString(font, label, x + NODE_W - 7 - font.width(label), py - 4, 0xFFC8D4DE, false);
        }
    }

    private void pin(GuiGraphics g, int cx, int cy, PinType t, boolean filled) {
        int c = 0xFF000000 | t.color;
        if (t == PinType.EXEC) {
            g.fill(cx - 3, cy - 3, cx + 4, cy + 4, c);
            if (!filled) g.fill(cx - 2, cy - 2, cx + 3, cy + 3, 0xFF202C37);
        } else {
            g.fill(cx - 3, cy - 2, cx + 4, cy + 3, c);
            g.fill(cx - 2, cy - 3, cx + 3, cy + 4, c);
            if (!filled) g.fill(cx - 1, cy - 1, cx + 2, cy + 2, 0xFF202C37);
        }
    }

    private void drawPalette(GuiGraphics g, int mx, int my) {
        g.fill(0, TOP, PAL_W, height, 0xFF141D26);
        g.enableScissor(0, TOP, PAL_W, height);
        int y = TOP + 4 - palScroll;
        NodeType hover = null;
        for (Object o : palette) {
            if (o instanceof String cat) {
                g.drawString(font, cat.toUpperCase(), 6, y + 1, 0xFF5E7A90, false);
                y += 11;
            } else {
                NodeType t = (NodeType) o;
                boolean over = mx < PAL_W && my >= y && my < y + 11 && my >= TOP;
                if (over) hover = t;
                g.fill(3, y, PAL_W - 4, y + 10, over ? 0xFF2B3B4A : 0xFF1A2631);
                g.fill(3, y, 6, y + 10, t.color);
                g.drawString(font, t.title, 10, y + 1, 0xFFE4ECF2, false);
                y += 11;
            }
        }
        g.disableScissor();
        if (hover != null && !hover.help.isEmpty()) g.renderTooltip(font, font.split(Component.literal(hover.help), 200), mx, my);
    }

    private void drawCode(GuiGraphics g) {
        int x0 = width - CODE_W;
        g.fill(x0, TOP, width, height, 0xFF0A0F14);
        g.renderOutline(x0, TOP, CODE_W, height - TOP, 0xFF26343F);
        g.drawString(font, "Generated Lua", x0 + 4, TOP + 3, 0xFF3AC8FF, false);
        g.enableScissor(x0 + 1, TOP + 14, width - 1, height - 1);
        int y = TOP + 16 - codeScroll;
        for (String line : codeLines) {
            int col = line.trim().startsWith("--") ? 0xFF6E8294 : colorFor(line);
            g.drawString(font, font.plainSubstrByWidth(line, CODE_W - 8), x0 + 4, y, col, false);
            y += 9;
        }
        g.disableScissor();
    }

    private static int colorFor(String line) {
        String t = line.trim();
        if (t.startsWith("while ") || t.startsWith("for ") || t.startsWith("if ") || t.equals("end") || t.equals("else")) return 0xFF7FB0FF;
        if (t.startsWith("local ")) return 0xFFB9E7C0;
        return 0xFFE4ECF2;
    }

    // ---- input --------------------------------------------------------------------------------------------------

    private void commitEdit() {
        if (editNode != null) {
            NodeType.Pin p = editNode.type.in.get(editPin);
            editNode.values.put(p.name(), editBox.getValue());
            dirty = true;
        }
        editNode = null;
        editBox.setVisible(false);
        editBox.setFocused(false);
    }

    private void startEdit(Node n, int pin) {
        commitEdit();
        editNode = n;
        editPin = pin;
        NodeType.Pin p = n.type.in.get(pin);
        editBox.setX((int) (cx0() + (sx(n) + 10 - cx0()) * zoom));
        editBox.setY((int) (TOP + (pinY(n, pin) - 6 - TOP) * zoom));
        editBox.setWidth((int) ((NODE_W - 20) * zoom));
        editBox.setValue(n.value(p));
        editBox.setVisible(true);
        setFocused(editBox);
        editBox.setFocused(true);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int btn) {
        if (editNode != null && !(mx >= editBox.getX() && mx < editBox.getX() + editBox.getWidth() && my >= editBox.getY() && my < editBox.getY() + 12)) commitEdit();
        if (super.mouseClicked(mx, my, btn)) return true;
        if (mx < PAL_W && my >= TOP) {
            int y = TOP + 4 - palScroll;
            for (Object o : palette) {
                if (o instanceof String) {
                    y += 11;
                    continue;
                }
                if (my >= y && my < y + 11) {
                    int off = (spawn++ % 8) * 18;
                    Node n = graph.add((NodeType) o, 20 + off - panX + (cx1() - cx0() - NODE_W) / 4.0, 20 + off - panY);
                    dirty = true;
                    return true;
                }
                y += 11;
            }
            return true;
        }
        if (mx < cx0() || mx >= cx1() || my < TOP) return false;
        mx = cx0() + (mx - cx0()) / zoom;
        my = TOP + (my - TOP) / zoom;
        for (int idx = graph.nodes.size() - 1; idx >= 0; idx--) {
            Node n = graph.nodes.get(idx);
            double x = sx(n), y = sy(n);
            if (mx < x - 5 || mx > x + NODE_W + 5 || my < y || my > y + nodeH(n)) continue;
            for (int i = 0; i < n.type.out.size(); i++) {
                if (Math.abs(mx - outX(n)) < 7 && Math.abs(my - pinY(n, i)) < 6) {
                    if (btn == 1) {
                        graph.disconnectOutput(n.id, i);
                        dirty = true;
                    } else {
                        linkNode = n;
                        linkPin = i;
                    }
                    return true;
                }
            }
            for (int i = 0; i < n.type.in.size(); i++) {
                if (Math.abs(mx - inX(n)) < 7 && Math.abs(my - pinY(n, i)) < 6) {
                    if (btn == 1) {
                        graph.disconnectInput(n.id, i);
                        dirty = true;
                    } else {
                        NodeGraph.Link l = graph.linkTo(n.id, i);
                        if (l != null) { // pick the wire back up to move it
                            linkNode = graph.node(l.fromNode());
                            linkPin = l.fromPin();
                            graph.disconnectInput(n.id, i);
                            dirty = true;
                        }
                    }
                    return true;
                }
            }
            if (my < y + HEAD) {
                if (btn == 1) {
                    graph.remove(n);
                    dirty = true;
                } else {
                    dragNode = n;
                    dragDX = mx - x;
                    dragDY = my - y;
                    graph.nodes.remove(n);
                    graph.nodes.add(n);
                }
                return true;
            }
            for (int i = 0; i < n.type.in.size(); i++) {
                NodeType.Pin p = n.type.in.get(i);
                if (p.type().isData() && graph.linkTo(n.id, i) == null && Math.abs(my - pinY(n, i)) < 6 && mx < x + NODE_W * 0.75) {
                    startEdit(n, i);
                    return true;
                }
            }
            return true;
        }
        if (btn == 0 || btn == 2) panning = true;
        return true;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int btn, double dx, double dy) {
        if (dragNode != null) {
            mx = cx0() + (mx - cx0()) / zoom;
            my = TOP + (my - TOP) / zoom;
            dragNode.x = mx - dragDX - cx0() - panX;
            dragNode.y = my - dragDY - TOP - panY;
            return true;
        }
        if (panning) {
            panX += dx / zoom;
            panY += dy / zoom;
            return true;
        }
        return super.mouseDragged(mx, my, btn, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int btn) {
        if (linkNode != null) {
            mx = cx0() + (mx - cx0()) / zoom;
            my = TOP + (my - TOP) / zoom;
            for (Node n : graph.nodes) {
                for (int i = 0; i < n.type.in.size(); i++) {
                    if (Math.abs(mx - inX(n)) < 9 && Math.abs(my - pinY(n, i)) < 7) {
                        if (graph.connect(linkNode.id, linkPin, n.id, i)) dirty = true;
                        else status = "Those pins don't match: flow connects to flow, data to a compatible type";
                    }
                }
            }
            linkNode = null;
        }
        dragNode = null;
        panning = false;
        return super.mouseReleased(mx, my, btn);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sxs, double sys) {
        if (mx < PAL_W) {
            palScroll = Math.max(0, palScroll - (int) (sys * 22));
            return true;
        }
        if (showCode && mx >= cx1()) {
            codeScroll = Math.max(0, codeScroll - (int) (sys * 27));
            return true;
        }
        if (hasShiftDown()) {
            panX += sys * 30 / zoom;
        } else if (hasControlDown()) {
            panY += sys * 30 / zoom;
        } else {
            double nz = Math.max(0.4, Math.min(2.5, zoom * (sys > 0 ? 1.1 : 1 / 1.1)));
            double px = (mx - cx0()) / zoom - panX, py = (my - TOP) / zoom - panY; // node-space point under the cursor
            zoom = nz;
            panX = (mx - cx0()) / zoom - px;
            panY = (my - TOP) / zoom - py;
        }
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (editNode != null) {
            if (key == 257 || key == 335) {
                commitEdit();
                return true;
            }
            if (key == 256) {
                editNode = null;
                editBox.setVisible(false);
                return true;
            }
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public void onClose() {
        commitEdit();
        lastGraph = graph;
        lastName = nameBox.getValue();
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
