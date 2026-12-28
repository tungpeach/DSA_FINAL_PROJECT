package gui;

import benchmark.ReferenceOracle;
import engine.LazyHeapEngine;
import engine.TreeSetEngine;
import engine.TrendingEngine;
import model.Event;
import model.ItemCount;

import javax.swing.*;
import java.awt.*;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.List;

public class MainFrame extends JFrame {
    private static final int TICK_MS = 100;
    private static final int EVENTS_PER_SEC = 5;
    private static final Map<String, String[]> SOURCES = Map.of(
            "music", new String[]{"Pop", "Rock", "Jazz", "Rap", "EDM", "Ballad"},
            "sports", new String[]{"Football", "Tennis", "Basketball", "F1", "Golf"},
            "news", new String[]{"Economy", "Weather", "Tech", "Health", "Travel"});

    private final JComboBox<String> algoBox = new JComboBox<>(new String[]{"Naive", "TreeSet", "LazyHeap"});
    private final JComboBox<String> sourceBox = new JComboBox<>(new String[]{"music", "sports", "news"});
    private final JSpinner wSpin = new JSpinner(new SpinnerNumberModel(60, 1, 3600, 5));
    private final JSpinner kSpin = new JSpinner(new SpinnerNumberModel(5, 1, 10, 1));
    private final JSlider speed = new JSlider(1, 20, 5);
    private final JButton playBtn = new JButton("Play");
    private final JLabel fileLabel = new JLabel("Source: sample stream");

    private final ChartPanel chart = new ChartPanel();
    private final JTextArea log = new JTextArea(9, 40);
    private final JLabel topLabel = new JLabel(), rateLabel = new JLabel(), latencyLabel = new JLabel(),
            ramLabel = new JLabel(), oracleLabel = new JLabel();

    private final javax.swing.Timer timer = new javax.swing.Timer(TICK_MS, e -> advance((long) TICK_MS * speed.getValue()));
    private final Random rng = new Random();
    private final ArrayDeque<Event> mirror = new ArrayDeque<>();
    private final Map<String, Integer> added = new TreeMap<>(), expired = new TreeMap<>();

    private TrendingEngine engine, oracle;
    private List<Event> csv;
    private int csvIndex;
    private long now, engineNs, pushed, carry;
    private boolean oracleOk;

    public MainFrame() {
        super("Top-k Trending (Sliding Window)");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        add(buildControls(), BorderLayout.WEST);
        add(buildCenter(), BorderLayout.CENTER);
        add(buildStats(), BorderLayout.EAST);

        algoBox.addActionListener(e -> reset());
        sourceBox.addActionListener(e -> { csv = null; fileLabel.setText("Source: sample stream"); reset(); });
        wSpin.addChangeListener(e -> reset());
        kSpin.addChangeListener(e -> refresh());

        reset();
        pack();
        setLocationRelativeTo(null);
    }

    private JPanel buildControls() {
        JPanel p = new JPanel(new GridLayout(0, 1, 0, 4));
        p.setBorder(BorderFactory.createTitledBorder("Controls"));
        add(p, "Algorithm", algoBox);
        add(p, "Sample stream", sourceBox);
        p.add(button("Open .csv file", this::openCsv));
        p.add(fileLabel);
        add(p, "Window w (seconds)", wSpin);
        add(p, "Top k", kSpin);
        add(p, "Speed (x)", speed);
        playBtn.addActionListener(e -> setPlaying(!timer.isRunning()));
        p.add(playBtn);
        p.add(button("Step (+1 second)", () -> { setPlaying(false); advance(1000); }));
        p.add(button("Reset", this::reset));
        p.add(button("Inject Burst", this::burst));
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.add(p, BorderLayout.NORTH);
        return wrap;
    }

    private JPanel buildCenter() {
        JPanel p = new JPanel(new BorderLayout(0, 6));
        chart.setBorder(BorderFactory.createTitledBorder("Current Top-k"));
        log.setEditable(false);
        JScrollPane scroll = new JScrollPane(log);
        scroll.setBorder(BorderFactory.createTitledBorder("Incoming / expired events"));
        p.add(chart, BorderLayout.CENTER);
        p.add(scroll, BorderLayout.SOUTH);
        return p;
    }

    private JPanel buildStats() {
        JPanel p = new JPanel(new GridLayout(0, 1, 0, 4));
        p.setBorder(BorderFactory.createTitledBorder("Metrics"));
        add(p, "Top 1", topLabel);
        add(p, "Throughput (events/sec)", rateLabel);
        add(p, "topK latency", latencyLabel);
        add(p, "Memory used (JVM)", ramLabel);
        add(p, "Oracle Check", oracleLabel);
        topLabel.setFont(topLabel.getFont().deriveFont(Font.BOLD, 18f));
        oracleLabel.setFont(topLabel.getFont());
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.add(p, BorderLayout.NORTH);
        wrap.setPreferredSize(new Dimension(230, 0));
        return wrap;
    }

    private static void add(JPanel p, String title, JComponent c) {
        p.add(new JLabel(title));
        p.add(c);
    }

    private static JButton button(String text, Runnable action) {
        JButton b = new JButton(text);
        b.addActionListener(e -> action.run());
        return b;
    }

    private void setPlaying(boolean play) {
        if (play) timer.start(); else timer.stop();
        playBtn.setText(play ? "Pause" : "Play");
    }

    private void reset() {
        setPlaying(false);
        long w = ((Number) wSpin.getValue()).longValue() * 1000;
        engine = switch (algoBox.getSelectedIndex()) {
            case 0 -> new ReferenceOracle(w);
            case 1 -> new TreeSetEngine(w);
            default -> new LazyHeapEngine(w);
        };
        oracle = new ReferenceOracle(w);
        now = engineNs = pushed = carry = 0;
        csvIndex = 0;
        oracleOk = true;
        mirror.clear();
        added.clear();
        expired.clear();
        log.setText("");
        refresh();
    }

    private void push(Event ev) {
        long t0 = System.nanoTime();
        engine.push(ev);
        engineNs += System.nanoTime() - t0;
        oracle.push(ev);
        pushed++;
        mirror.addLast(ev);
        added.merge(ev.itemId, 1, Integer::sum);
    }

    private void advance(long deltaMs) {
        now += deltaMs;
        if (csv != null) {
            while (csvIndex < csv.size() && csv.get(csvIndex).timestamp <= now) push(csv.get(csvIndex++));
        } else {
            String[] items = SOURCES.get((String) sourceBox.getSelectedItem());
            carry += deltaMs * EVENTS_PER_SEC;
            for (; carry >= 1000; carry -= 1000) {

                int i = Math.min(rng.nextInt(items.length), rng.nextInt(items.length));
                push(new Event(now, items[i]));
            }
        }
        long t0 = System.nanoTime();
        engine.advanceTime(now);
        engineNs += System.nanoTime() - t0;
        oracle.advanceTime(now);
        refresh();
        if (csv != null && csvIndex == csv.size() && mirror.isEmpty()) setPlaying(false);
    }

    private void burst() {
        for (int i = 0; i < 150; i++) {
            String item = (csv != null) ? "sports" : (i % 5 == 0 ? "Tennis" : "Football");
            push(new Event(now, item));
        }
        log.append("t=" + now / 1000 + "s  *** INJECT BURST (sports) ***\n");
        refresh();
    }

    private void refresh() {
        long cutoff = now - ((Number) wSpin.getValue()).longValue() * 1000;
        while (!mirror.isEmpty() && mirror.peekFirst().timestamp <= cutoff) {
            expired.merge(mirror.removeFirst().itemId, 1, Integer::sum);
        }
        if (!added.isEmpty()) log.append("t=" + now / 1000 + "s  + in: " + added + "\n");
        if (!expired.isEmpty()) log.append("t=" + now / 1000 + "s  - expired: " + expired + "\n");
        added.clear();
        expired.clear();
        if (log.getDocument().getLength() > 8000) log.replaceRange("", 0, 4000);
        log.setCaretPosition(log.getDocument().getLength());

        int k = (Integer) kSpin.getValue();
        long t0 = System.nanoTime();
        List<ItemCount> top = engine.topK(k);
        long latency = System.nanoTime() - t0;

        oracleOk &= top.equals(oracle.topK(k));

        chart.setData(top);
        topLabel.setText(top.isEmpty() ? "—" : top.get(0).itemId + " (" + top.get(0).count + ")");
        rateLabel.setText(engineNs == 0 ? "—" : String.format("%,.0f", pushed * 1e9 / engineNs));
        latencyLabel.setText(String.format("%.1f µs", latency / 1000.0));
        Runtime rt = Runtime.getRuntime();
        ramLabel.setText(String.format("%.1f MB", (rt.totalMemory() - rt.freeMemory()) / 1048576.0));
        oracleLabel.setText(oracleOk ? "PASS" : "FAIL");
        oracleLabel.setForeground(oracleOk ? new Color(30, 140, 60) : Color.RED);
    }

    private void openCsv() {
        setPlaying(false);
        JFileChooser fc = new JFileChooser(new File("."));
        if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        try {
            List<Event> list = new ArrayList<>();
            for (String line : Files.readAllLines(fc.getSelectedFile().toPath(), StandardCharsets.UTF_8)) {
                String[] c = line.split(",");
                if (c.length < 2 || !c[0].trim().matches("\\d+")) continue;
                list.add(new Event(Long.parseLong(c[0].trim()) * 1000, c[1].trim()));
            }
            if (list.isEmpty()) throw new IOException("No lines in timestamp,itemId format");
            list.sort(Comparator.comparingLong(ev -> ev.timestamp));
            long base = list.get(0).timestamp;
            csv = list.stream().map(ev -> new Event(ev.timestamp - base, ev.itemId)).toList();
            fileLabel.setText("Source: " + fc.getSelectedFile().getName());
            reset();
        } catch (IOException | NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Cannot read file: " + ex.getMessage());
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new MainFrame().setVisible(true));
    }
}