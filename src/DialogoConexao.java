import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.ListCellRenderer;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingWorker;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/**
 * Janela "Conectar a um servidor": o usuário informa IP e porta do registry,
 * clica em Procurar (listarRegistry) e escolhe um dos nomes publicados, ou
 * digita o nome. A conexão é feita aqui mesmo; erros aparecem na própria janela.
 */
final class DialogoConexao extends JDialog {

    private static final long serialVersionUID = 1L;

    private final transient GerenciadorConexoes gerenciador;
    private final transient Set<String> jaConectados;
    private final transient Consumer<Conexao> aoConectar;
    private final transient Consumer<String> log;

    private final Estilo.CampoTexto campoIp;
    private final Estilo.CampoTexto campoPorta;
    private final Estilo.CampoTexto campoNome = new Estilo.CampoTexto("", "Escolha acima ou digite o nome", null, false);
    private final Estilo.Botao botaoProcurar = new Estilo.Botao("Procurar",
            new Estilo.Icone(Estilo.Icone.Forma.BUSCA, 16, null), Estilo.Botao.Tipo.SECUNDARIO).comAltura(40);
    private final Estilo.Botao botaoCancelar = new Estilo.Botao("Cancelar", null, Estilo.Botao.Tipo.SECUNDARIO);
    private final Estilo.Botao botaoConectar = new Estilo.Botao("Conectar", null, Estilo.Botao.Tipo.PRIMARIO);

    private final JLabel rotuloLista = Estilo.rotuloSecao("SERVIDORES NO REGISTRY");
    private final CardLayout cartasLista = new CardLayout();
    private final JPanel painelLista = Estilo.transparente(cartasLista);
    private final JLabel rotuloAviso = new JLabel("", SwingConstants.CENTER);
    private final DefaultListModel<String> modeloNomes = new DefaultListModel<>();
    private final JList<String> listaNomes = new JList<>(modeloNomes);
    private final JLabel rotuloErro = Estilo.rotulo(" ", Estilo.fonte(Font.PLAIN, 13f), Estilo.VERMELHO_TEXTO);

    private boolean ocupado;

    DialogoConexao(JFrame dono, GerenciadorConexoes gerenciador, String ip, String porta,
                   Set<String> jaConectados, Consumer<Conexao> aoConectar, Consumer<String> log) {
        super(dono, "Conectar a um servidor", true);
        this.gerenciador = gerenciador;
        this.jaConectados = jaConectados;
        this.aoConectar = aoConectar;
        this.log = log;
        campoIp = new Estilo.CampoTexto(ip, "127.0.0.1", null, true);
        campoPorta = new Estilo.CampoTexto(porta, "1099", null, true);
        montar();
        ligarEventos();
        atualizarBotaoConectar();
        pack();
        setSize(560, getHeight() + 24); // folga para uma mensagem de erro de duas linhas
        setResizable(false);
        setLocationRelativeTo(dono);
    }

    String getIp() {
        return campoIp.getText().trim();
    }

    String getPorta() {
        return campoPorta.getText().trim();
    }

    // ============================ Montagem ============================

    private void montar() {
        JPanel corpo = new JPanel(new GridBagLayout());
        corpo.setBackground(Estilo.PAINEL);
        corpo.setBorder(new EmptyBorder(24, 28, 16, 28));
        GridBagConstraints g = new GridBagConstraints();
        g.gridx = 0;
        g.weightx = 1;
        g.fill = GridBagConstraints.HORIZONTAL;
        g.anchor = GridBagConstraints.NORTHWEST;

        g.gridy = 0;
        corpo.add(Estilo.rotulo("Conectar a um servidor", Estilo.fonte(Font.BOLD, 20f), Estilo.TEXTO), g);
        g.gridy = 1;
        g.insets = new Insets(4, 0, 0, 0);
        corpo.add(Estilo.rotulo(Estilo.html("Informe onde está o RMI Registry e escolha um dos servidores publicados nele.", 490, false),
                Estilo.fonte(Font.PLAIN, 14f), Estilo.SUAVE), g);

        // IP | Porta | Procurar
        JPanel linhaEndereco = Estilo.transparente(new GridBagLayout());
        GridBagConstraints e = new GridBagConstraints();
        e.gridy = 0;
        e.anchor = GridBagConstraints.SOUTHWEST;
        e.fill = GridBagConstraints.HORIZONTAL;
        e.gridx = 0;
        e.weightx = 1;
        linhaEndereco.add(campoComRotulo("Endereço IP", campoIp), e);
        e.gridx = 1;
        e.weightx = 0;
        e.insets = new Insets(0, 12, 0, 0);
        JComponent porta = campoComRotulo("Porta", campoPorta);
        porta.setPreferredSize(new Dimension(110, porta.getPreferredSize().height));
        linhaEndereco.add(porta, e);
        e.gridx = 2;
        e.fill = GridBagConstraints.NONE;
        linhaEndereco.add(botaoProcurar, e);
        g.gridy = 2;
        g.insets = new Insets(20, 0, 0, 0);
        corpo.add(linhaEndereco, g);

        // Lista de nomes encontrados
        g.gridy = 3;
        g.insets = new Insets(20, 0, 8, 0);
        corpo.add(rotuloLista, g);

        Estilo.Cartao caixaAviso = new Estilo.Cartao(new BorderLayout(), null, Estilo.BORDA_CAMPO, 14);
        caixaAviso.setTracejado(true);
        rotuloAviso.setFont(Estilo.fonte(Font.PLAIN, 14f));
        rotuloAviso.setForeground(Estilo.SUAVE);
        rotuloAviso.setBorder(new EmptyBorder(0, 24, 0, 24));
        caixaAviso.add(rotuloAviso, BorderLayout.CENTER);
        avisarNaLista("Clique em Procurar para listar os servidores deste registry.");

        listaNomes.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        listaNomes.setCellRenderer(new RenderizadorNome());
        listaNomes.setBackground(Estilo.PAINEL);
        listaNomes.setBorder(null);

        painelLista.add(caixaAviso, "aviso");
        painelLista.add(Estilo.rolagem(listaNomes, Estilo.PAINEL), "lista");
        painelLista.setPreferredSize(new Dimension(10, 174));
        g.gridy = 4;
        g.insets = new Insets(0, 0, 0, 0);
        g.fill = GridBagConstraints.BOTH;
        corpo.add(painelLista, g);

        g.gridy = 5;
        g.fill = GridBagConstraints.HORIZONTAL;
        g.insets = new Insets(18, 0, 0, 0);
        corpo.add(campoComRotulo("Nome do servidor", campoNome), g);

        g.gridy = 6;
        g.insets = new Insets(8, 0, 0, 0);
        corpo.add(rotuloErro, g);

        g.gridy = 7;
        g.weighty = 1;
        corpo.add(Estilo.transparente(new BorderLayout()), g);

        // Rodapé com os botões
        JPanel rodape = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        rodape.setBackground(new Color(0xF9FAFB));
        rodape.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Estilo.BORDA), new EmptyBorder(14, 18, 14, 18)));
        rodape.add(botaoCancelar);
        rodape.add(botaoConectar);

        JPanel raiz = new JPanel(new BorderLayout());
        raiz.setBackground(Estilo.PAINEL);
        raiz.add(corpo, BorderLayout.CENTER);
        raiz.add(rodape, BorderLayout.SOUTH);
        setContentPane(raiz);
        getRootPane().setDefaultButton(botaoConectar);
    }

    private static JComponent campoComRotulo(String texto, JComponent campo) {
        JPanel p = Estilo.transparente(new BorderLayout(0, 6));
        p.add(Estilo.rotulo(texto, Estilo.fonte(Font.BOLD, 13f), Estilo.TEXTO_2), BorderLayout.NORTH);
        p.add(campo, BorderLayout.CENTER);
        return p;
    }

    private void ligarEventos() {
        botaoProcurar.addActionListener(e -> procurar());
        botaoCancelar.addActionListener(e -> dispose());
        botaoConectar.addActionListener(e -> conectar());
        getRootPane().registerKeyboardAction(e -> dispose(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
        listaNomes.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && listaNomes.getSelectedValue() != null) {
                campoNome.setText(listaNomes.getSelectedValue());
            }
        });
        listaNomes.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && listaNomes.getSelectedValue() != null) {
                    conectar();
                }
            }
        });
        DocumentListener aoDigitar = new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                mudou();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                mudou();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                mudou();
            }
        };
        campoNome.getDocument().addDocumentListener(aoDigitar);
        campoIp.getDocument().addDocumentListener(aoDigitar);
        campoPorta.getDocument().addDocumentListener(aoDigitar);
        campoIp.addActionListener(e -> procurar());
        campoPorta.addActionListener(e -> procurar());
    }

    private void mudou() {
        rotuloErro.setText(" ");
        listaNomes.repaint();
        atualizarBotaoConectar();
    }

    private void atualizarBotaoConectar() {
        String nome = campoNome.getText().trim();
        botaoConectar.setText(ocupado ? "Conectando..." : nome.isEmpty() ? "Conectar" : "Conectar a " + nome);
        botaoConectar.setEnabled(!ocupado && !nome.isEmpty());
        botaoProcurar.setEnabled(!ocupado);
        botaoConectar.revalidate();
    }

    private void avisarNaLista(String texto) {
        rotuloAviso.setText(Estilo.html(texto, 430, true));
        cartasLista.show(painelLista, "aviso");
    }

    // ============================ Ações ============================

    private Integer lerPorta() {
        try {
            int p = Integer.parseInt(getPorta());
            if (p >= 1 && p <= 65535) {
                return p;
            }
        } catch (NumberFormatException e) {
            // cai no erro abaixo
        }
        rotuloErro.setText("Porta inválida: " + getPorta());
        return null;
    }

    private void procurar() {
        Integer porta = lerPorta();
        String ip = getIp();
        if (porta == null) {
            return;
        }
        if (ip.isEmpty()) {
            rotuloErro.setText("Informe o endereço IP.");
            return;
        }
        rotuloLista.setText("PUBLICADOS EM " + ip + ":" + porta);
        avisarNaLista("Consultando o registry...");
        ocupado = true;
        atualizarBotaoConectar();
        new SwingWorker<String[], Void>() {
            @Override
            protected String[] doInBackground() throws Exception {
                return GerenciadorConexoes.listarRegistry(ip, porta);
            }

            @Override
            protected void done() {
                ocupado = false;
                try {
                    String[] nomes = get();
                    log.accept("registry " + ip + ":" + porta + " -> " + String.join(", ", nomes));
                    modeloNomes.clear();
                    for (String n : nomes) {
                        modeloNomes.addElement(n);
                    }
                    if (nomes.length == 0) {
                        avisarNaLista("Nenhum servidor publicado em " + ip + ":" + porta + ".");
                    } else {
                        cartasLista.show(painelLista, "lista");
                        int i = primeiroDisponivel(nomes);
                        listaNomes.setSelectedIndex(i);
                    }
                } catch (ExecutionException e) {
                    avisarNaLista("<b style='color:#B91C1C'>Não foi possível consultar o registry.</b><br>"
                            + Invocador.descreverErro(e.getCause()));
                    log.accept("ERRO ao consultar o registry " + ip + ":" + porta + ": "
                            + Invocador.descreverErro(e.getCause()));
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                atualizarBotaoConectar();
            }
        }.execute();
    }

    private int primeiroDisponivel(String[] nomes) {
        for (int i = 0; i < nomes.length; i++) {
            if (!estaConectado(nomes[i])) {
                return i;
            }
        }
        return 0;
    }

    private boolean estaConectado(String nome) {
        return jaConectados.contains(nome + "@" + getIp() + ":" + getPorta());
    }

    private void conectar() {
        Integer porta = lerPorta();
        String ip = getIp();
        String nome = campoNome.getText().trim();
        if (porta == null || nome.isEmpty() || ocupado) {
            return;
        }
        if (ip.isEmpty()) {
            rotuloErro.setText("Informe o endereço IP.");
            return;
        }
        String destino = nome + "@" + ip + ":" + porta;
        log.accept("Conectando a " + destino + "...");
        ocupado = true;
        atualizarBotaoConectar();
        new SwingWorker<Conexao, Void>() {
            @Override
            protected Conexao doInBackground() throws Exception {
                return gerenciador.conectar(ip, porta, nome);
            }

            @Override
            protected void done() {
                ocupado = false;
                try {
                    Conexao c = get();
                    aoConectar.accept(c);
                    dispose();
                    return;
                } catch (ExecutionException e) {
                    String erro = Invocador.descreverErro(e.getCause());
                    rotuloErro.setText(Estilo.html("Não foi possível conectar a " + destino + ": " + erro, 490, false));
                    log.accept("ERRO ao conectar a " + destino + ": " + erro);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                atualizarBotaoConectar();
            }
        }.execute();
    }

    // ============================ Renderizador ============================

    /** Linha da lista de nomes: botão de opção, nome e etiqueta "já conectado" / "disponível". */
    private final class RenderizadorNome extends Estilo.Cartao implements ListCellRenderer<String> {
        private static final long serialVersionUID = 1L;
        private final Radio radio = new Radio();
        private final JLabel nome = Estilo.rotulo("", Estilo.fonte(Font.BOLD, 14f), Estilo.TEXTO);
        private final Etiqueta etiqueta = new Etiqueta();

        RenderizadorNome() {
            super(new BorderLayout(12, 0), Estilo.PAINEL, Estilo.BORDA, 14);
            setBorder(new EmptyBorder(14, 14, 14, 14));
            add(radio, BorderLayout.WEST);
            add(nome, BorderLayout.CENTER);
            add(etiqueta, BorderLayout.EAST);
        }

        @Override
        public Component getListCellRendererComponent(JList<? extends String> lista, String valor, int indice,
                                                      boolean selecionado, boolean foco) {
            nome.setText(valor);
            radio.marcado = selecionado;
            boolean conectado = estaConectado(valor);
            etiqueta.definir(conectado ? "já conectado" : "disponível",
                    conectado ? Estilo.TEXTO_2 : Estilo.VERDE_TEXTO,
                    conectado ? Estilo.FUNDO : Estilo.VERDE_FUNDO);
            setCores(selecionado ? Estilo.AZUL_CLARO : Estilo.PAINEL, selecionado ? Estilo.AZUL_BORDA : Estilo.BORDA);
            return comEspaco;
        }

        /** Envolve a linha para deixar 8 px de espaço entre uma e outra. */
        private final JPanel comEspaco = new JPanel(new BorderLayout());

        {
            comEspaco.setBackground(Estilo.PAINEL);
            comEspaco.setBorder(new EmptyBorder(0, 0, 8, 0));
            comEspaco.add(this, BorderLayout.CENTER);
        }
    }

    /** Círculo de seleção (botão de opção) desenhado. */
    private static final class Radio extends JComponent {
        private static final long serialVersionUID = 1L;
        boolean marcado;

        Radio() {
            setPreferredSize(new Dimension(18, 18));
        }

        @Override
        protected void paintComponent(java.awt.Graphics g) {
            java.awt.Graphics2D g2 = Estilo.suavizar(g);
            int y = (getHeight() - 18) / 2;
            if (marcado) {
                g2.setColor(Estilo.AZUL);
                g2.fillOval(0, y, 18, 18);
                g2.setColor(Color.WHITE);
                g2.fillOval(5, y + 5, 8, 8);
            } else {
                g2.setColor(Estilo.PAINEL);
                g2.fillOval(1, y + 1, 16, 16);
                g2.setColor(Estilo.CINZA);
                g2.setStroke(new java.awt.BasicStroke(2f));
                g2.drawOval(1, y + 1, 16, 16);
            }
            g2.dispose();
        }
    }

    /** Etiqueta arredondada (pílula) com texto pequeno. */
    static final class Etiqueta extends JLabel {
        private static final long serialVersionUID = 1L;
        private Color fundo = Estilo.FUNDO;

        Etiqueta() {
            setFont(Estilo.fonte(Font.PLAIN, 12f));
            setBorder(new EmptyBorder(3, 9, 3, 9));
            setHorizontalAlignment(SwingConstants.CENTER);
        }

        void definir(String texto, Color cor, Color novoFundo) {
            setText(texto);
            setForeground(cor);
            fundo = novoFundo;
        }

        @Override
        protected void paintComponent(java.awt.Graphics g) {
            java.awt.Graphics2D g2 = Estilo.suavizar(g);
            g2.setColor(fundo);
            int h = getPreferredSize().height;
            int y = (getHeight() - h) / 2;
            g2.fillRoundRect(0, y, getWidth(), h, h, h);
            g2.dispose();
            super.paintComponent(g);
        }
    }
}
