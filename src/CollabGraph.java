import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.util.*;
import java.util.List;

/**
 * Γράφος συνεργασιών: κάθε κόμβος είναι ένα πρόσωπο (σκηνοθέτης, ηθοποιός, συγγραφέας, developer)
 * και κάθε ακμή σημαίνει ότι οι δύο εμφανίζονται μαζί σε κάποια καταχώρηση της συλλογής.
 *
 * Η διάταξη υπολογίζεται με μια απλή προσομοίωση δυνάμεων (Fruchterman–Reingold):
 * όλοι οι κόμβοι απωθούνται μεταξύ τους, οι συνδεδεμένοι έλκονται, και η «θερμοκρασία»
 * μειώνεται σταδιακά ώστε ο γράφος να ηρεμεί. Ο χρήστης μπορεί να σύρει κόμβους,
 * να μετακινήσει/μεγεθύνει τον καμβά και με διπλό κλικ να ανοίξει το προφίλ.
 */
public class CollabGraph extends JComponent {

    static final class Node {
        final String name; final String role; final List<String> titles = new ArrayList<>();
        double x, y, dx, dy; boolean pinned;
        Node(String name, String role) { this.name = name; this.role = role; }
        int weight() { return titles.size(); }
    }
    static final class Edge { final Node a, b; int w; Edge(Node a, Node b) { this.a = a; this.b = b; } }

    private final List<Node> nodes = new ArrayList<>();
    private final List<Edge> edges = new ArrayList<>();
    private final Map<Node, Set<Node>> nbrs = new HashMap<>();
    private final Main app;
    private double zoom = 1, panX, panY, temperature = 60;
    private Node hover, dragging, highlight;
    private Point lastDrag;
    private final javax.swing.Timer sim;

    // ── Δημιουργια απο τη συλλογη ────────────────────────────────────────────
    static CollabGraph build(Main app, List<MediaItem> items, int minItems, int maxNodes) {
        Map<String, Node> byKey = new HashMap<>();
        Map<String, Map<String, Integer>> roleCount = new HashMap<>();
        List<List<String>> groups = new ArrayList<>();
        for (MediaItem i : items) {
            List<String[]> ppl = people(i);
            List<String> keys = new ArrayList<>();
            for (String[] p : ppl) {
                String k = Main.norm(p[0]);
                if (k.isEmpty() || keys.contains(k)) continue;
                keys.add(k);
                byKey.computeIfAbsent(k, kk -> new Node(p[0], p[1])).titles.add(i.getTitle());
                roleCount.computeIfAbsent(k, kk -> new HashMap<>()).merge(p[1], 1, Integer::sum);
            }
            groups.add(keys);
        }
        // Κρατα τους πιο «συχνους», μεχρι maxNodes
        Set<String> keep = new HashSet<>();
        byKey.entrySet().stream().filter(e -> e.getValue().weight() >= minItems)
                .sorted((a, b) -> b.getValue().weight() - a.getValue().weight())
                .limit(maxNodes).forEach(e -> keep.add(e.getKey()));
        Map<String, Node> finalNodes = new LinkedHashMap<>();
        for (String k : keep) {
            Node n = byKey.get(k);
            String role = roleCount.get(k).entrySet().stream().max(Map.Entry.comparingByValue()).get().getKey();
            Node m = new Node(n.name, role); m.titles.addAll(n.titles);
            finalNodes.put(k, m);
        }
        CollabGraph g = new CollabGraph(app);
        g.nodes.addAll(finalNodes.values());
        Map<String, Edge> em = new HashMap<>();
        for (List<String> grp : groups)
            for (int a = 0; a < grp.size(); a++) for (int b = a + 1; b < grp.size(); b++) {
                Node na = finalNodes.get(grp.get(a)), nb = finalNodes.get(grp.get(b));
                if (na == null || nb == null) continue;
                String key = grp.get(a).compareTo(grp.get(b)) < 0 ? grp.get(a) + "|" + grp.get(b) : grp.get(b) + "|" + grp.get(a);
                em.computeIfAbsent(key, k -> new Edge(na, nb)).w++;
            }
        g.edges.addAll(em.values());
        for (Node n : g.nodes) g.nbrs.put(n, new HashSet<>());
        for (Edge e : g.edges) { g.nbrs.get(e.a).add(e.b); g.nbrs.get(e.b).add(e.a); }
        // Τυχαια αρχικη θεση σε κυκλο
        Random r = new Random(7);
        for (Node n : g.nodes) { double ang = r.nextDouble() * Math.PI * 2, rad = 50 + r.nextDouble() * 250; n.x = Math.cos(ang) * rad; n.y = Math.sin(ang) * rad; }
        return g;
    }

    static List<String[]> people(MediaItem i) {
        List<String[]> out = new ArrayList<>();
        if (i instanceof Movie m) { split(m.getDirector(), "Σκηνοθέτης", out); split(m.getActors(), "Ηθοποιός", out); }
        else if (i instanceof Series s) split(s.getActors(), "Ηθοποιός", out);
        else if (i instanceof Book b) split(b.getAuthor(), "Συγγραφέας", out);
        else if (i instanceof VideoGame g) split(g.getDeveloper(), "Developer", out);
        return out;
    }
    private static void split(String csv, String role, List<String[]> out) {
        if (csv == null) return;
        for (String p : csv.split(",")) if (!p.trim().isEmpty()) out.add(new String[]{p.trim(), role});
    }

    private CollabGraph(Main app) {
        this.app = app;
        setOpaque(true);
        setToolTipText("");
        sim = new javax.swing.Timer(16, e -> { step(); repaint(); });
        MouseAdapter ma = new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) {
                requestFocusInWindow();
                dragging = nodeAt(e.getPoint()); lastDrag = e.getPoint();
                if (dragging != null) { dragging.pinned = true; temperature = Math.max(temperature, 18); sim.start(); }
            }
            @Override public void mouseDragged(MouseEvent e) {
                if (dragging != null) {
                    Point2D w = toWorld(e.getPoint()); dragging.x = w.getX(); dragging.y = w.getY();
                } else if (lastDrag != null) {
                    panX += e.getX() - lastDrag.x; panY += e.getY() - lastDrag.y;
                }
                lastDrag = e.getPoint(); repaint();
            }
            @Override public void mouseReleased(MouseEvent e) { if (dragging != null) dragging.pinned = false; dragging = null; lastDrag = null; }
            @Override public void mouseMoved(MouseEvent e) {
                Node n = nodeAt(e.getPoint());
                if (n != hover) { hover = n; setCursor(Cursor.getPredefinedCursor(n == null ? Cursor.MOVE_CURSOR : Cursor.HAND_CURSOR)); repaint(); }
            }
            @Override public void mouseClicked(MouseEvent e) {
                Node n = nodeAt(e.getPoint());
                if (n != null && e.getClickCount() == 2) app.openPersonDialog(n.name);
            }
            @Override public void mouseWheelMoved(MouseWheelEvent e) {
                double f = Math.pow(1.12, -e.getPreciseWheelRotation());
                double nz = Math.max(0.25, Math.min(4, zoom * f));
                // ζουμ γυρω απο τη θεση του ποντικιου
                Point2D w = toWorld(e.getPoint());
                zoom = nz;
                Point2D s2 = toScreen(w.getX(), w.getY());
                panX += e.getX() - s2.getX(); panY += e.getY() - s2.getY();
                repaint();
            }
        };
        addMouseListener(ma); addMouseMotionListener(ma); addMouseWheelListener(ma);
        setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
        sim.start();
    }

    // ── Προσομοιωση δυναμεων ─────────────────────────────────────────────────
    private void step() {
        int n = nodes.size();
        if (n == 0) { sim.stop(); return; }
        double k = 70;   // ιδανικη αποσταση
        for (Node a : nodes) { a.dx = 0; a.dy = 0; }
        for (int i = 0; i < n; i++) for (int j = i + 1; j < n; j++) {
            Node a = nodes.get(i), b = nodes.get(j);
            double dx = a.x - b.x, dy = a.y - b.y, d2 = Math.max(0.01, dx * dx + dy * dy), d = Math.sqrt(d2);
            double f = k * k / d;
            a.dx += dx / d * f; a.dy += dy / d * f; b.dx -= dx / d * f; b.dy -= dy / d * f;
        }
        for (Edge e : edges) {
            double dx = e.a.x - e.b.x, dy = e.a.y - e.b.y, d = Math.max(0.1, Math.hypot(dx, dy));
            double f = d * d / k * (0.6 + 0.4 * Math.min(3, e.w));
            e.a.dx -= dx / d * f; e.a.dy -= dy / d * f; e.b.dx += dx / d * f; e.b.dy += dy / d * f;
        }
        for (Node a : nodes) {   // ηπια ελξη προς το κεντρο, ωστε τα ασυνδετα κομματια να μη φευγουν
            a.dx -= a.x * 0.02 * k; a.dy -= a.y * 0.02 * k;
            if (a.pinned) continue;
            double d = Math.max(0.1, Math.hypot(a.dx, a.dy)), lim = Math.min(d, temperature);
            a.x += a.dx / d * lim; a.y += a.dy / d * lim;
        }
        temperature *= 0.985;
        if (temperature < 0.4 && dragging == null) sim.stop();
    }

    // ── Συντεταγμενες ────────────────────────────────────────────────────────
    private Point2D toScreen(double x, double y) { return new Point2D.Double(getWidth() / 2.0 + panX + x * zoom, getHeight() / 2.0 + panY + y * zoom); }
    private Point2D toWorld(Point p) { return new Point2D.Double((p.x - getWidth() / 2.0 - panX) / zoom, (p.y - getHeight() / 2.0 - panY) / zoom); }
    private double radius(Node n) { return 5 + Math.sqrt(n.weight()) * 4; }
    private Node nodeAt(Point p) {
        Node best = null; double bd = Double.MAX_VALUE;
        for (Node n : nodes) {
            Point2D s = toScreen(n.x, n.y);
            double d = s.distance(p);
            if (d <= radius(n) * zoom + 4 && d < bd) { best = n; bd = d; }
        }
        return best;
    }

    static Color roleColor(String role) {
        return switch (role) {
            case "Σκηνοθέτης" -> Theme.movieCol();
            case "Ηθοποιός"   -> Theme.seriesCol();
            case "Συγγραφέας" -> Theme.bookCol();
            default           -> Theme.gameCol();
        };
    }

    void highlight(String query) {
        highlight = null;
        if (query == null || query.isBlank()) { repaint(); return; }
        String q = Main.norm(query);
        for (Node n : nodes) if (Main.norm(n.name).contains(q)) { highlight = n; break; }
        if (highlight != null) {   // κεντραρε τον κομβο
            panX = -highlight.x * zoom; panY = -highlight.y * zoom;
        }
        repaint();
    }

    @Override protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setColor(Theme.bg()); g2.fillRect(0, 0, getWidth(), getHeight());
        if (nodes.isEmpty()) {
            g2.setColor(Theme.txtMuted()); g2.setFont(Fonts.ui(Font.PLAIN, 14));
            String m = "Δεν βρέθηκαν συνεργασίες — πρόσθεσε σκηνοθέτες, ηθοποιούς ή συγγραφείς στις καταχωρήσεις.";
            g2.drawString(m, (getWidth() - g2.getFontMetrics().stringWidth(m)) / 2, getHeight() / 2);
            g2.dispose(); return;
        }
        Node focus = hover != null ? hover : highlight;
        Set<Node> near = focus == null ? Set.of() : nbrs.getOrDefault(focus, Set.of());
        for (Edge e : edges) {
            boolean on = focus != null && (e.a == focus || e.b == focus);
            Point2D a = toScreen(e.a.x, e.a.y), b = toScreen(e.b.x, e.b.y);
            g2.setColor(on ? Theme.accent() : focus == null ? Theme.border() : Theme.mix(Theme.border(), Theme.bg(), 0.6f));
            g2.setStroke(new BasicStroke((float) Math.min(4, 0.8 + e.w * 0.7) * (on ? 1.5f : 1f)));
            g2.draw(new Line2D.Double(a, b));
        }
        for (Node n : nodes) {
            Point2D s = toScreen(n.x, n.y);
            double r = radius(n) * zoom;
            boolean dim = focus != null && n != focus && !near.contains(n);
            Color c = roleColor(n.role);
            g2.setColor(dim ? Theme.mix(c, Theme.bg(), 0.7f) : c);
            g2.fill(new Ellipse2D.Double(s.getX() - r, s.getY() - r, 2 * r, 2 * r));
            if (n == focus) {
                g2.setColor(Theme.txt()); g2.setStroke(new BasicStroke(2f));
                g2.draw(new Ellipse2D.Double(s.getX() - r - 3, s.getY() - r - 3, 2 * r + 6, 2 * r + 6));
            }
            boolean label = n == focus || near.contains(n) || (focus == null && (n.weight() >= 2 || zoom > 1.6));
            if (label) {
                g2.setFont(Fonts.ui(n == focus ? Font.BOLD : Font.PLAIN, n == focus ? 13 : 11));
                FontMetrics fm = g2.getFontMetrics();
                int tw = fm.stringWidth(n.name);
                float tx = (float) (s.getX() - tw / 2.0), ty = (float) (s.getY() + r + fm.getAscent() + 2);
                g2.setColor(Theme.mix(Theme.bg(), Theme.txt(), 0.0f));
                g2.fill(new RoundRectangle2D.Float(tx - 3, ty - fm.getAscent(), tw + 6, fm.getHeight(), 6, 6));
                g2.setColor(dim ? Theme.txtMuted() : Theme.txt());
                g2.drawString(n.name, tx, ty - 2);
            }
        }
        g2.dispose();
    }

    @Override public String getToolTipText(MouseEvent e) {
        Node n = nodeAt(e.getPoint());
        if (n == null) return null;
        StringBuilder b = new StringBuilder("<html><b>").append(esc(n.name)).append("</b> · ").append(esc(n.role))
                .append("<br>").append(n.weight()).append(n.weight() == 1 ? " καταχώρηση" : " καταχωρήσεις")
                .append(" · ").append(nbrs.get(n).size()).append(" συνεργάτες");
        for (String t : n.titles.subList(0, Math.min(6, n.titles.size()))) b.append("<br>• ").append(esc(t));
        if (n.titles.size() > 6) b.append("<br>…");
        return b.append("<br><i>Διπλό κλικ για το προφίλ</i></html>").toString();
    }
    private static String esc(String s) { return s.replace("&", "&amp;").replace("<", "&lt;"); }

    int nodeCount() { return nodes.size(); }
    int edgeCount() { return edges.size(); }
    void stop() { sim.stop(); }

    // ── Παραθυρο ─────────────────────────────────────────────────────────────
    static void open(Main app) {
        List<MediaItem> items = app.items();
        int maxW = 1;
        Map<String, Integer> w = new HashMap<>();
        for (MediaItem i : items) for (String[] p : people(i)) maxW = Math.max(maxW, w.merge(Main.norm(p[0]), 1, Integer::sum));
        JDialog dlg = new JDialog(app, "Γράφος συνεργασιών", true);
        JPanel root = new JPanel(new BorderLayout()); root.setBackground(Theme.surface());
        JPanel holder = new JPanel(new BorderLayout());
        JLabel info = new JLabel(); info.setFont(Theme.FONT_SMALL); info.setForeground(Theme.txtMuted());
        int startMin = w.values().stream().filter(v -> v >= 2).count() >= 12 ? 2 : 1;
        JSpinner minSp = new JSpinner(new SpinnerNumberModel(startMin, 1, Math.max(1, maxW), 1));
        minSp.setPreferredSize(new Dimension(60, 28));
        CollabGraph[] cur = new CollabGraph[1];
        Runnable rebuild = () -> {
            if (cur[0] != null) cur[0].stop();
            holder.removeAll();
            cur[0] = build(app, items, (Integer) minSp.getValue(), 160);
            holder.add(cur[0], BorderLayout.CENTER);
            info.setText(cur[0].nodeCount() + " πρόσωπα · " + cur[0].edgeCount() + " συνεργασίες  ·  σύρε για μετακίνηση, ροδέλα για zoom, διπλό κλικ για προφίλ");
            holder.revalidate(); holder.repaint();
        };
        minSp.addChangeListener(e -> rebuild.run());
        JTextField find = new JTextField(16); find.setFont(Theme.FONT_BODY);
        find.setToolTipText("Βρες πρόσωπο");
        find.addActionListener(e -> cur[0].highlight(find.getText()));
        find.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) { cur[0].highlight(find.getText()); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { cur[0].highlight(find.getText()); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) {}
        });
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6)); top.setBackground(Theme.surface());
        top.setBorder(new EmptyBorder(4, 8, 4, 8));
        JLabel l1 = new JLabel("Ελάχιστες εμφανίσεις:"); l1.setFont(Theme.FONT_SMALL); l1.setForeground(Theme.txt());
        JLabel l2 = new JLabel("   Αναζήτηση:"); l2.setFont(Theme.FONT_SMALL); l2.setForeground(Theme.txt());
        top.add(l1); top.add(minSp); top.add(l2); top.add(find);
        String[] roles = {"Σκηνοθέτης", "Ηθοποιός", "Συγγραφέας", "Developer"};
        for (String r : roles) {
            JLabel lg = new JLabel("<html><font color='" + String.format("#%06x", roleColor(r).getRGB() & 0xffffff) + "'>&#9679;</font> " + r + "</html>");
            lg.setFont(Theme.FONT_SMALL); lg.setForeground(Theme.txtMuted()); top.add(lg);
        }
        JPanel bottom = new JPanel(new BorderLayout()); bottom.setBackground(Theme.surface()); bottom.setBorder(new EmptyBorder(6, 12, 8, 12));
        bottom.add(info, BorderLayout.WEST);
        root.add(top, BorderLayout.NORTH); root.add(holder, BorderLayout.CENTER); root.add(bottom, BorderLayout.SOUTH);
        rebuild.run();
        dlg.setContentPane(root);
        dlg.getRootPane().registerKeyboardAction(e -> dlg.dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
        dlg.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        dlg.addWindowListener(new WindowAdapter() { @Override public void windowClosed(WindowEvent e) { cur[0].stop(); } });
        Dimension scr = Toolkit.getDefaultToolkit().getScreenSize();
        dlg.setSize(Math.min(1100, scr.width - 80), Math.min(760, scr.height - 80));
        dlg.setLocationRelativeTo(app); dlg.setVisible(true);
    }
}
