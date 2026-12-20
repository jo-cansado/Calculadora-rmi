import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.awt.RenderingHints;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.font.TextAttribute;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.border.AbstractBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.basic.BasicScrollBarUI;

/**
 * Cores, fontes e componentes desenhados à mão usados pela interface gráfica.
 *
 * Tudo aqui é Swing puro (sem bibliotecas externas): botões, campos e cartões
 * arredondados são pintados sobrescrevendo paintComponent.
 */
final class Estilo {

    // ----- Cores -----
    static final Color FUNDO = new Color(0xF3F4F6);
    static final Color PAINEL = Color.WHITE;
    static final Color BORDA = new Color(0xE5E7EB);
    static final Color BORDA_CAMPO = new Color(0xD1D5DB);
    static final Color DIVISOR = new Color(0xF0F1F3);
    static final Color TEXTO = new Color(0x111827);
    static final Color TEXTO_2 = new Color(0x374151);
    static final Color SUAVE = new Color(0x4B5563);
    static final Color DICA = new Color(0x6B7280);
    static final Color AZUL = new Color(0x2563EB);
    static final Color AZUL_ESCURO = new Color(0x1D4ED8);
    static final Color AZUL_CLARO = new Color(0xEFF4FF);
    static final Color AZUL_BORDA = new Color(0x93B4FB);
    static final Color VERDE = new Color(0x16A34A);
    static final Color VERDE_FUNDO = new Color(0xECFDF3);
    static final Color VERDE_BORDA = new Color(0xBBF7D0);
    static final Color VERDE_TEXTO = new Color(0x15803D);
    static final Color VERDE_ESCURO = new Color(0x14532D);
    static final Color VERMELHO = new Color(0xDC2626);
    static final Color VERMELHO_FUNDO = new Color(0xFEF2F2);
    static final Color VERMELHO_BORDA = new Color(0xFECACA);
    static final Color VERMELHO_TEXTO = new Color(0xB91C1C);
    static final Color VERMELHO_ESCURO = new Color(0x7F1D1D);
    static final Color AMBAR = new Color(0xD97706);
    static final Color CINZA = new Color(0x9CA3AF);

    // ----- Fontes (usa a primeira família instalada da lista) -----
    static final String FAMILIA = escolherFamilia(
            "Inter", "Segoe UI", "Ubuntu", "Noto Sans", "DejaVu Sans", Font.SANS_SERIF);
    static final String FAMILIA_MONO = escolherFamilia(
            "JetBrains Mono", "Cascadia Mono", "Consolas", "Ubuntu Mono", "DejaVu Sans Mono", Font.MONOSPACED);

    private Estilo() {
    }

    private static String escolherFamilia(String... preferidas) {
        List<String> instaladas = Arrays.asList(
                GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames());
        for (String f : preferidas) {
            if (instaladas.contains(f)) {
                return f;
            }
        }
        return preferidas[preferidas.length - 1];
    }

    static Font fonte(int estilo, float tamanho) {
        return new Font(FAMILIA, estilo, 1).deriveFont(tamanho);
    }

    static Font mono(int estilo, float tamanho) {
        return new Font(FAMILIA_MONO, estilo, 1).deriveFont(tamanho);
    }

    /**
     * Texto HTML com quebra de linha numa largura fixa. O HTML do Swing
     * multiplica "px" por 1,3, por isso a largura é dividida antes.
     */
    static String html(String texto, int larguraPx, boolean centralizado) {
        return "<html><div style='width:" + Math.round(larguraPx / 1.3f) + "px"
                + (centralizado ? ";text-align:center" : "") + "'>" + texto + "</div></html>";
    }

    static JLabel rotulo(String texto, Font fonte, Color cor) {
        JLabel r = new JLabel(texto) {
            private static final long serialVersionUID = 1L;

            /** Folga de 3 px: em telas com escala (HiDPI) o texto pode sair um pouco mais largo que o medido. */
            @Override
            public Dimension getPreferredSize() {
                Dimension d = super.getPreferredSize();
                if (!isPreferredSizeSet() && getText() != null && !getText().startsWith("<html>")) {
                    d.width += 3;
                }
                return d;
            }
        };
        r.setFont(fonte);
        r.setForeground(cor);
        return r;
    }

    /** Título pequeno em maiúsculas, com espaçamento entre letras (ex.: "SERVIDORES CONECTADOS"). */
    static JLabel rotuloSecao(String texto) {
        Map<TextAttribute, Object> atributos = new HashMap<>();
        atributos.put(TextAttribute.TRACKING, 0.06f);
        return rotulo(texto, fonte(Font.BOLD, 12f).deriveFont(atributos), SUAVE);
    }

    static JPanel transparente(LayoutManager layout) {
        JPanel p = new JPanel(layout);
        p.setOpaque(false);
        return p;
    }

    static Graphics2D suavizar(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        return g2;
    }

    /** JScrollPane sem borda e com barras finas e arredondadas. */
    static JScrollPane rolagem(Component conteudo, Color fundo) {
        JScrollPane s = new JScrollPane(conteudo);
        s.setBorder(null);
        s.getViewport().setBackground(fundo);
        s.setBackground(fundo);
        s.getVerticalScrollBar().setUI(new BarraRolagemUI());
        s.getHorizontalScrollBar().setUI(new BarraRolagemUI());
        s.getVerticalScrollBar().setUnitIncrement(16);
        s.getVerticalScrollBar().setPreferredSize(new Dimension(10, 10));
        s.getHorizontalScrollBar().setPreferredSize(new Dimension(10, 10));
        return s;
    }

    // ======================================================================

    /** Painel com fundo arredondado e borda fina (os "cartões" da tela). */
    static class Cartao extends JPanel {
        private static final long serialVersionUID = 1L;
        private Color fundo;
        private Color borda;
        private final int raio;
        private boolean tracejado;

        Cartao(LayoutManager layout, Color fundo, Color borda, int raio) {
            super(layout);
            this.fundo = fundo;
            this.borda = borda;
            this.raio = raio;
            setOpaque(false);
        }

        void setCores(Color novoFundo, Color novaBorda) {
            fundo = novoFundo;
            borda = novaBorda;
            repaint();
        }

        void setTracejado(boolean valor) {
            tracejado = valor;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = suavizar(g);
            int r = Math.min(raio, getHeight());
            RoundRectangle2D forma = new RoundRectangle2D.Double(0.5, 0.5, getWidth() - 1.0, getHeight() - 1.0, r, r);
            if (fundo != null) {
                g2.setColor(fundo);
                g2.fill(forma);
            }
            if (borda != null) {
                g2.setColor(borda);
                g2.setStroke(tracejado
                        ? new BasicStroke(1.2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 1f, new float[] {5f, 4f}, 0f)
                        : new BasicStroke(1f));
                g2.draw(forma);
            }
            g2.dispose();
        }
    }

    /** Bolinha colorida de status. */
    static class Bolinha extends JComponent {
        private static final long serialVersionUID = 1L;
        private Color cor;

        Bolinha(Color cor, int tamanho) {
            this.cor = cor;
            Dimension d = new Dimension(tamanho, tamanho);
            setPreferredSize(d);
            setMinimumSize(d);
            setMaximumSize(d);
        }

        void setCor(Color nova) {
            cor = nova;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = suavizar(g);
            int t = Math.min(getWidth(), getHeight());
            g2.setColor(cor);
            g2.fill(new Ellipse2D.Double((getWidth() - t) / 2.0, (getHeight() - t) / 2.0, t, t));
            g2.dispose();
        }
    }

    // ======================================================================

    /** Botão arredondado pintado à mão. */
    static class Botao extends JButton {
        private static final long serialVersionUID = 1L;

        enum Tipo { PRIMARIO, SECUNDARIO, PERIGO, TEXTO }

        private final Tipo tipo;
        private int altura = 38;

        Botao(String texto, Icon icone, Tipo tipo) {
            super(texto, icone);
            this.tipo = tipo;
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setRolloverEnabled(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setFont(fonte(Font.BOLD, 14f));
            setBorder(new EmptyBorder(0, 16, 0, 16));
            setIconTextGap(8);
            switch (tipo) {
                case PRIMARIO: setForeground(Color.WHITE); break;
                case PERIGO: setForeground(VERMELHO_TEXTO); break;
                default: setForeground(TEXTO_2); break;
            }
        }

        Botao comAltura(int novaAltura) {
            altura = novaAltura;
            return this;
        }

        @Override
        public Dimension getPreferredSize() {
            FontMetrics fm = getFontMetrics(getFont());
            Insets in = getInsets();
            int largura = in.left + in.right + (getText() == null ? 0 : fm.stringWidth(getText()));
            if (getIcon() != null) {
                largura += getIcon().getIconWidth() + (getText() == null || getText().isEmpty() ? 0 : getIconTextGap());
            }
            return new Dimension(largura, altura);
        }

        @Override
        public Dimension getMaximumSize() {
            return new Dimension(Integer.MAX_VALUE, altura);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = suavizar(g);
            if (!isEnabled()) {
                g2.setComposite(java.awt.AlphaComposite.getInstance(java.awt.AlphaComposite.SRC_OVER, 0.45f));
            }
            boolean sobre = getModel().isRollover() && isEnabled();
            boolean apertado = getModel().isArmed() && getModel().isPressed();
            RoundRectangle2D forma = new RoundRectangle2D.Double(0.5, 0.5, getWidth() - 1.0, getHeight() - 1.0, 14, 14);
            switch (tipo) {
                case PRIMARIO:
                    g2.setColor(apertado ? AZUL_ESCURO.darker() : sobre ? AZUL_ESCURO : AZUL);
                    g2.fill(forma);
                    break;
                case TEXTO:
                    if (sobre || apertado) {
                        g2.setColor(apertado ? BORDA : FUNDO);
                        g2.fill(forma);
                    }
                    break;
                default:
                    g2.setColor(apertado ? BORDA : sobre ? new Color(0xF9FAFB) : PAINEL);
                    g2.fill(forma);
                    g2.setColor(BORDA_CAMPO);
                    g2.draw(forma);
                    break;
            }
            if (isFocusOwner()) {
                g2.setColor(new Color(37, 99, 235, 110));
                g2.setStroke(new BasicStroke(2f));
                g2.draw(new RoundRectangle2D.Double(1.5, 1.5, getWidth() - 3.0, getHeight() - 3.0, 12, 12));
            }

            // Ícone + texto centralizados
            FontMetrics fm = g2.getFontMetrics(getFont());
            String texto = getText() == null ? "" : getText();
            Icon icone = getIcon();
            int larguraIcone = icone == null ? 0 : icone.getIconWidth() + (texto.isEmpty() ? 0 : getIconTextGap());
            int larguraTotal = larguraIcone + fm.stringWidth(texto);
            int x = (getWidth() - larguraTotal) / 2;
            if (icone != null) {
                icone.paintIcon(this, g2, x, (getHeight() - icone.getIconHeight()) / 2);
            }
            g2.setFont(getFont());
            g2.setColor(getForeground());
            g2.drawString(texto, x + larguraIcone, (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
            g2.dispose();
        }
    }

    // ======================================================================

    /** Campo de texto arredondado, com texto de dica e ícone opcional à esquerda. */
    static class CampoTexto extends JTextField {
        private static final long serialVersionUID = 1L;
        private final String dica;
        private final transient Icon icone;

        CampoTexto(String texto, String dica, Icon icone, boolean monoespacado) {
            super(texto);
            this.dica = dica;
            this.icone = icone;
            setOpaque(false);
            setFont(monoespacado ? mono(Font.PLAIN, 15f) : fonte(Font.PLAIN, 14f));
            setForeground(TEXTO);
            setCaretColor(TEXTO);
            setSelectionColor(new Color(0xBFD3FE));
            setSelectedTextColor(TEXTO);
            setBorder(new BordaCampo(icone == null ? 12 : 36));
            addFocusListener(new FocusAdapter() {
                @Override
                public void focusGained(FocusEvent e) {
                    repaint();
                }

                @Override
                public void focusLost(FocusEvent e) {
                    repaint();
                }
            });
        }

        @Override
        public Dimension getPreferredSize() {
            Dimension d = super.getPreferredSize();
            return new Dimension(d.width, 40);
        }

        @Override
        public Dimension getMaximumSize() {
            return new Dimension(Integer.MAX_VALUE, 40);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = suavizar(g);
            g2.setColor(isEditable() ? PAINEL : FUNDO);
            g2.fill(new RoundRectangle2D.Double(0.5, 0.5, getWidth() - 1.0, getHeight() - 1.0, 14, 14));
            if (icone != null) {
                icone.paintIcon(this, g2, 12, (getHeight() - icone.getIconHeight()) / 2);
            }
            if (getText().isEmpty() && dica != null) {
                Insets in = getInsets();
                g2.setFont(fonte(Font.PLAIN, 14f));
                g2.setColor(DICA);
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString(dica, in.left, (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /** Borda arredondada que fica azul quando o campo tem foco. */
    static class BordaCampo extends AbstractBorder {
        private static final long serialVersionUID = 1L;
        private final int esquerda;

        BordaCampo(int esquerda) {
            this.esquerda = esquerda;
        }

        @Override
        public void paintBorder(Component c, Graphics g, int x, int y, int w, int h) {
            Graphics2D g2 = suavizar(g);
            boolean foco = c.isFocusOwner();
            g2.setColor(foco ? AZUL : BORDA_CAMPO);
            g2.setStroke(new BasicStroke(foco ? 1.6f : 1f));
            g2.draw(new RoundRectangle2D.Double(x + 0.8, y + 0.8, w - 1.6, h - 1.6, 14, 14));
            g2.dispose();
        }

        @Override
        public Insets getBorderInsets(Component c) {
            return new Insets(2, esquerda, 2, 12);
        }

        @Override
        public Insets getBorderInsets(Component c, Insets insets) {
            insets.set(2, esquerda, 2, 12);
            return insets;
        }
    }

    // ======================================================================

    /** Barra de rolagem fina, sem setas. */
    static class BarraRolagemUI extends BasicScrollBarUI {
        @Override
        protected void configureScrollBarColors() {
            thumbColor = BORDA_CAMPO;
            trackColor = new Color(0, 0, 0, 0);
        }

        @Override
        protected JButton createDecreaseButton(int orientation) {
            return botaoInvisivel();
        }

        @Override
        protected JButton createIncreaseButton(int orientation) {
            return botaoInvisivel();
        }

        private static JButton botaoInvisivel() {
            JButton b = new JButton();
            Dimension zero = new Dimension(0, 0);
            b.setPreferredSize(zero);
            b.setMinimumSize(zero);
            b.setMaximumSize(zero);
            return b;
        }

        @Override
        protected void paintTrack(Graphics g, JComponent c, java.awt.Rectangle r) {
            // trilho transparente
        }

        @Override
        protected void paintThumb(Graphics g, JComponent c, java.awt.Rectangle r) {
            if (r.isEmpty() || !scrollbar.isEnabled()) {
                return;
            }
            Graphics2D g2 = suavizar(g);
            g2.setColor(isThumbRollover() ? CINZA : thumbColor);
            boolean vertical = scrollbar.getOrientation() == JScrollBar.VERTICAL;
            double x = r.x + (vertical ? 2 : 0);
            double y = r.y + (vertical ? 0 : 2);
            double w = r.width - (vertical ? 4 : 0);
            double h = r.height - (vertical ? 0 : 4);
            g2.fill(new RoundRectangle2D.Double(x, y, w, h, 6, 6));
            g2.dispose();
        }
    }

    // ======================================================================

    /** Ícones simples desenhados com linhas (grade de 24 x 24, como os ícones de traço da web). */
    static final class Icone implements Icon {

        enum Forma { MAIS, ATUALIZAR, FECHAR, BUSCA, EXECUTAR, SETA_BAIXO, SETA_DIREITA, ALERTA, CALCULADORA }

        private final Forma forma;
        private final int tamanho;
        private final Color cor;

        /** cor null = usa a cor do texto do componente. */
        Icone(Forma forma, int tamanho, Color cor) {
            this.forma = forma;
            this.tamanho = tamanho;
            this.cor = cor;
        }

        @Override
        public int getIconWidth() {
            return tamanho;
        }

        @Override
        public int getIconHeight() {
            return tamanho;
        }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = suavizar(g);
            g2.translate(x, y);
            g2.scale(tamanho / 24.0, tamanho / 24.0);
            g2.setColor(cor != null ? cor : c.getForeground());
            g2.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            switch (forma) {
                case MAIS:
                    linha(g2, 12, 5, 12, 19);
                    linha(g2, 5, 12, 19, 12);
                    break;
                case FECHAR:
                    linha(g2, 18, 6, 6, 18);
                    linha(g2, 6, 6, 18, 18);
                    break;
                case BUSCA:
                    g2.draw(new Ellipse2D.Double(4, 4, 14, 14));
                    linha(g2, 20, 20, 16, 16);
                    break;
                case ATUALIZAR:
                    g2.draw(new Arc2D.Double(3.5, 3.5, 17, 17, 80, 290, Arc2D.OPEN));
                    caminho(g2, false, 16.5, 2.5, 20.2, 6.6, 15.4, 8.6);
                    break;
                case EXECUTAR:
                    caminho(g2, true, 7, 4.5, 7, 19.5, 19.5, 12);
                    break;
                case SETA_BAIXO:
                    caminho(g2, false, 6, 9, 12, 15, 18, 9);
                    break;
                case SETA_DIREITA:
                    caminho(g2, false, 9, 6, 15, 12, 9, 18);
                    break;
                case ALERTA:
                    g2.draw(new Ellipse2D.Double(3, 3, 18, 18));
                    linha(g2, 12, 7.5, 12, 13);
                    g2.fill(new Ellipse2D.Double(10.8, 15.3, 2.4, 2.4));
                    break;
                case CALCULADORA:
                    g2.draw(new RoundRectangle2D.Double(5, 2.5, 14, 19, 4, 4));
                    linha(g2, 8.5, 7, 15.5, 7);
                    for (int i = 0; i < 3; i++) {
                        for (int j = 0; j < 3; j++) {
                            g2.fill(new Ellipse2D.Double(8.1 + i * 3.5, 10.6 + j * 3.4, 1.8, 1.8));
                        }
                    }
                    break;
                default:
                    break;
            }
            g2.dispose();
        }

        private static void linha(Graphics2D g2, double x1, double y1, double x2, double y2) {
            g2.draw(new Line2D.Double(x1, y1, x2, y2));
        }

        private static void caminho(Graphics2D g2, boolean preencher, double... pontos) {
            Path2D p = new Path2D.Double();
            p.moveTo(pontos[0], pontos[1]);
            for (int i = 2; i < pontos.length; i += 2) {
                p.lineTo(pontos[i], pontos[i + 1]);
            }
            if (preencher) {
                p.closePath();
                g2.fill(p);
            } else {
                g2.draw(p);
            }
        }
    }
}
