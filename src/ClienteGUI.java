import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.geom.RoundRectangle2D;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListModel;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.ListCellRenderer;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.UIManager;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/**
 * Cliente gráfico (Swing) da calculadora RMI.
 *
 * Layout: servidores conectados à esquerda, métodos do repositório no centro,
 * execução e resultado à direita e o log de chamadas remotas recolhível no
 * rodapé. A conexão é feita pela janela {@link DialogoConexao}.
 *
 * Toda chamada remota roda fora da thread da interface (SwingWorker), para a
 * janela não congelar enquanto espera a rede.
 *
 * Uso: java ClienteGUI [<ip> <porta> <nome>]...
 */
public final class ClienteGUI extends JFrame {

    private static final long serialVersionUID = 1L;
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final int MAX_HISTORICO = 4;

    private final transient GerenciadorConexoes gerenciador = new GerenciadorConexoes();

    // Último endereço usado na janela de conexão
    private String ultimoIp = "127.0.0.1";
    private String ultimaPorta = "1099";

    // Cabeçalho
    private final Estilo.Bolinha bolinhaResumo = new Estilo.Bolinha(Estilo.CINZA, 8);
    private final JLabel rotuloResumo = Estilo.rotulo("", Estilo.fonte(Font.PLAIN, 13f), Estilo.TEXTO_2);
    private final Estilo.Botao botaoConectarServidor = new Estilo.Botao("Conectar servidor",
            new Estilo.Icone(Estilo.Icone.Forma.MAIS, 16, null), Estilo.Botao.Tipo.PRIMARIO);

    // Servidores conectados (esquerda)
    private final DefaultListModel<Conexao> modeloServidores = new DefaultListModel<>();
    private final JList<Conexao> listaServidores = new JList<>(modeloServidores);
    private final transient Map<Conexao, Integer> quantidadeMetodos = new IdentityHashMap<>();
    private final transient Set<Conexao> semResposta = Collections.newSetFromMap(new IdentityHashMap<>());
    private final CardLayout cartasServidores = new CardLayout();
    private final JPanel painelServidores = Estilo.transparente(cartasServidores);
    private final Estilo.Botao botaoAtualizar = new Estilo.Botao("Atualizar",
            new Estilo.Icone(Estilo.Icone.Forma.ATUALIZAR, 14, null), Estilo.Botao.Tipo.SECUNDARIO).comAltura(36);
    private final Estilo.Botao botaoDesconectar = new Estilo.Botao("Desconectar",
            new Estilo.Icone(Estilo.Icone.Forma.FECHAR, 14, null), Estilo.Botao.Tipo.PERIGO).comAltura(36);

    // Repositório (centro)
    private final JPanel cabecalhoRepositorio = Estilo.transparente(new BorderLayout(0, 12));
    private final JLabel rotuloNomeRepositorio = Estilo.rotulo("", Estilo.fonte(Font.BOLD, 20f), Estilo.TEXTO);
    private final JLabel rotuloEnderecoRepositorio = Estilo.rotulo("", Estilo.mono(Font.PLAIN, 13f), Estilo.SUAVE);
    private final JLabel rotuloQuantidade = Estilo.rotulo("", Estilo.fonte(Font.PLAIN, 13f), Estilo.SUAVE);
    private final Estilo.CampoTexto campoBusca = new Estilo.CampoTexto("",
            "Filtrar por nome, ou digite o código e tecle Enter (buscarMetodo)",
            new Estilo.Icone(Estilo.Icone.Forma.BUSCA, 16, Estilo.DICA), false);
    private final JLabel rotuloErroBusca = Estilo.rotulo(" ", Estilo.fonte(Font.PLAIN, 13f), Estilo.VERMELHO_TEXTO);
    private final CardLayout cartasRepositorio = new CardLayout();
    private final JPanel painelRepositorio = Estilo.transparente(cartasRepositorio);
    private final DefaultListModel<DescricaoMetodo> modeloMetodos = new DefaultListModel<>();
    private final JList<DescricaoMetodo> listaMetodos = new JList<>(modeloMetodos);
    private final JLabel rotuloNenhumMetodo = Estilo.rotulo("", Estilo.fonte(Font.PLAIN, 14f), Estilo.SUAVE);
    private final JLabel rotuloOffline = Estilo.rotulo("", Estilo.fonte(Font.BOLD, 16f), Estilo.TEXTO);
    private transient List<DescricaoMetodo> todosMetodos = new ArrayList<>();
    private boolean ajustandoLista;

    // Execução (direita)
    private final CardLayout cartasExecucao = new CardLayout();
    private final JPanel painelExecucao = Estilo.transparente(cartasExecucao);
    private final JLabel rotuloAssinatura = Estilo.rotulo("", Estilo.mono(Font.BOLD, 18f), Estilo.TEXTO);
    private final JLabel rotuloDescricao = Estilo.rotulo("", Estilo.fonte(Font.PLAIN, 14f), Estilo.SUAVE);
    private final JPanel painelParametros = Estilo.transparente(new GridLayout(0, 2, 12, 12));
    private final transient List<Estilo.CampoTexto> camposParametros = new ArrayList<>();
    private final Estilo.Botao botaoExecutar = new Estilo.Botao("Executar",
            new Estilo.Icone(Estilo.Icone.Forma.EXECUTAR, 14, null), Estilo.Botao.Tipo.PRIMARIO).comAltura(44);
    private final Estilo.Cartao cartaoResultado = new Estilo.Cartao(new GridBagLayout(),
            Estilo.VERDE_FUNDO, Estilo.VERDE_BORDA, 16);
    private final JLabel rotuloTituloResultado = Estilo.rotuloSecao("RESULTADO");
    private final JLabel rotuloValorResultado = Estilo.rotulo("", Estilo.mono(Font.BOLD, 30f), Estilo.VERDE_ESCURO);
    private final JLabel rotuloExpressao = Estilo.rotulo("", Estilo.mono(Font.PLAIN, 13f), Estilo.VERDE_TEXTO);
    private final JPanel painelHistorico = Estilo.transparente(null);
    private final transient List<String[]> historico = new ArrayList<>();

    // Log e status (rodapé)
    private final JTextArea areaLog = new JTextArea();
    private final JScrollPane rolagemLog = Estilo.rolagem(areaLog, Estilo.PAINEL);
    private final JPanel painelLogAberto = new JPanel(new BorderLayout());
    private final Estilo.Botao botaoLog = new Estilo.Botao("Log de chamadas remotas (0)",
            new Estilo.Icone(Estilo.Icone.Forma.SETA_DIREITA, 14, null), Estilo.Botao.Tipo.TEXTO).comAltura(30);
    private final JLabel rotuloUltimoLog = Estilo.rotulo("", Estilo.mono(Font.PLAIN, 12f), Estilo.SUAVE);
    private final Estilo.Bolinha bolinhaStatus = new Estilo.Bolinha(Estilo.VERDE, 7);
    private final JLabel barraStatus = Estilo.rotulo("Pronto", Estilo.fonte(Font.PLAIN, 12f), Estilo.SUAVE);
    private int linhasLog;

    private transient DescricaoMetodo metodoSelecionado;
    private transient Conexao conexaoDoRepositorio;
    private int tarefasAtivas;

    public ClienteGUI() {
        super("Calculadora RMI — Cliente");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        montarTela();
        ligarEventos();
        mostrarRepositorio(null);
        atualizarResumo();
        atualizarEstado();
        setSize(1200, 780);
        setMinimumSize(new Dimension(1000, 640));
        setLocationRelativeTo(null);
    }

    public static void main(String[] args) {
        GerenciadorConexoes.configurarTimeouts();
        if (args.length % 3 != 0) {
            System.err.println("Uso: java ClienteGUI [<ip> <porta> <nome>]...");
            System.exit(1);
        }
        System.setProperty("awt.useSystemAAFontSettings", "lcd");
        System.setProperty("swing.aatext", "true");
        SwingUtilities.invokeLater(() -> {
            prepararVisual();
            ClienteGUI janela = new ClienteGUI();
            janela.setVisible(true);
            for (int i = 0; i < args.length; i += 3) {
                janela.conectar(args[i], args[i + 1], args[i + 2]);
            }
        });
    }

    // ============================ Montagem ============================

    private void montarTela() {
        JPanel corpo = new JPanel(new BorderLayout(16, 16));
        corpo.setBackground(Estilo.FUNDO);
        corpo.setBorder(new EmptyBorder(16, 16, 16, 16));
        corpo.add(montarServidores(), BorderLayout.WEST);
        corpo.add(montarRepositorio(), BorderLayout.CENTER);
        corpo.add(montarExecucao(), BorderLayout.EAST);

        JPanel raiz = new JPanel(new BorderLayout());
        raiz.setBackground(Estilo.FUNDO);
        raiz.add(montarCabecalho(), BorderLayout.NORTH);
        raiz.add(corpo, BorderLayout.CENTER);
        raiz.add(montarRodape(), BorderLayout.SOUTH);
        setContentPane(raiz);
    }

    private JComponent montarCabecalho() {
        JPanel cabecalho = new JPanel(new BorderLayout());
        cabecalho.setBackground(Estilo.PAINEL);
        cabecalho.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Estilo.BORDA), new EmptyBorder(11, 20, 11, 20)));

        JPanel marca = Estilo.transparente(new FlowLayout(FlowLayout.LEFT, 12, 0));
        marca.add(new Logotipo());
        JPanel titulos = Estilo.transparente(new GridLayout(2, 1));
        titulos.add(Estilo.rotulo("Calculadora RMI", Estilo.fonte(Font.BOLD, 16f), Estilo.TEXTO));
        titulos.add(Estilo.rotulo("Cliente", Estilo.fonte(Font.PLAIN, 12f), Estilo.SUAVE));
        marca.add(titulos);

        Estilo.Cartao pilula = new Estilo.Cartao(new FlowLayout(FlowLayout.LEFT, 8, 0), Estilo.FUNDO, null, 999);
        pilula.setBorder(new EmptyBorder(8, 6, 8, 8));
        pilula.add(bolinhaResumo);
        pilula.add(rotuloResumo);

        JPanel acoes = Estilo.transparente(new FlowLayout(FlowLayout.RIGHT, 12, 0));
        acoes.add(pilula);
        acoes.add(botaoConectarServidor);

        cabecalho.add(marca, BorderLayout.WEST);
        cabecalho.add(acoes, BorderLayout.EAST);
        return cabecalho;
    }

    private JComponent montarServidores() {
        listaServidores.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        listaServidores.setCellRenderer(new RenderizadorServidor());
        listaServidores.setBackground(Estilo.FUNDO);

        Estilo.Cartao vazio = new Estilo.Cartao(new BorderLayout(), null, Estilo.CINZA, 16);
        vazio.setTracejado(true);
        vazio.setBorder(new EmptyBorder(20, 16, 20, 16));
        vazio.add(Estilo.rotulo(Estilo.html("Os servidores que você conectar aparecem aqui.", 200, true),
                Estilo.fonte(Font.PLAIN, 14f), Estilo.SUAVE), BorderLayout.CENTER);
        JPanel topoVazio = Estilo.transparente(new BorderLayout());
        topoVazio.add(vazio, BorderLayout.NORTH);

        painelServidores.add(topoVazio, "vazio");
        painelServidores.add(Estilo.rolagem(listaServidores, Estilo.FUNDO), "lista");

        JPanel botoes = Estilo.transparente(new GridLayout(1, 2, 8, 0));
        botaoAtualizar.setFont(Estilo.fonte(Font.PLAIN, 13f));
        botaoDesconectar.setFont(Estilo.fonte(Font.PLAIN, 13f));
        botaoAtualizar.setBorder(new EmptyBorder(0, 8, 0, 8));
        botaoDesconectar.setBorder(new EmptyBorder(0, 8, 0, 8));
        botoes.add(botaoAtualizar);
        botoes.add(botaoDesconectar);

        JPanel coluna = Estilo.transparente(new BorderLayout(0, 10));
        JLabel titulo = Estilo.rotuloSecao("SERVIDORES CONECTADOS");
        titulo.setBorder(new EmptyBorder(4, 4, 0, 0));
        coluna.add(titulo, BorderLayout.NORTH);
        coluna.add(painelServidores, BorderLayout.CENTER);
        coluna.add(botoes, BorderLayout.SOUTH);
        coluna.setPreferredSize(new Dimension(250, 10));
        return coluna;
    }

    private JComponent montarRepositorio() {
        // Cabeçalho: nome, endereço, quantidade e busca
        JPanel linhaTitulo = Estilo.transparente(new BorderLayout(10, 0));
        JPanel nomeEndereco = Estilo.transparente(new FlowLayout(FlowLayout.LEFT, 0, 0));
        nomeEndereco.add(rotuloNomeRepositorio);
        nomeEndereco.add(Box.createHorizontalStrut(10));
        nomeEndereco.add(rotuloEnderecoRepositorio);
        linhaTitulo.add(nomeEndereco, BorderLayout.WEST);
        linhaTitulo.add(rotuloQuantidade, BorderLayout.EAST);
        JPanel busca = Estilo.transparente(new BorderLayout(0, 4));
        busca.add(campoBusca, BorderLayout.CENTER);
        busca.add(rotuloErroBusca, BorderLayout.SOUTH);
        cabecalhoRepositorio.add(linhaTitulo, BorderLayout.NORTH);
        cabecalhoRepositorio.add(busca, BorderLayout.CENTER);
        cabecalhoRepositorio.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Estilo.DIVISOR), new EmptyBorder(16, 20, 8, 20)));

        // Lista de métodos
        listaMetodos.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        listaMetodos.setCellRenderer(new RenderizadorMetodo());
        listaMetodos.setBackground(Estilo.PAINEL);
        JScrollPane rolagemMetodos = Estilo.rolagem(listaMetodos, Estilo.PAINEL);
        rolagemMetodos.setBorder(new EmptyBorder(8, 8, 8, 8));

        JPanel nenhum = Estilo.transparente(new FlowLayout(FlowLayout.CENTER, 0, 28));
        nenhum.add(rotuloNenhumMetodo);

        painelRepositorio.add(montarBoasVindas(), "boas-vindas");
        painelRepositorio.add(rolagemMetodos, "lista");
        painelRepositorio.add(nenhum, "nenhum");
        painelRepositorio.add(montarOffline(), "offline");
        painelRepositorio.add(centralizado(Estilo.rotulo("Consultando o repositório...",
                Estilo.fonte(Font.PLAIN, 14f), Estilo.SUAVE)), "carregando");

        Estilo.Cartao cartao = new Estilo.Cartao(new BorderLayout(), Estilo.PAINEL, Estilo.BORDA, 16);
        cartao.setBorder(new EmptyBorder(1, 1, 8, 1)); // a lista não cobre os cantos arredondados
        cartao.add(cabecalhoRepositorio, BorderLayout.NORTH);
        cartao.add(painelRepositorio, BorderLayout.CENTER);
        return cartao;
    }

    private JComponent montarBoasVindas() {
        JPanel p = Estilo.transparente(null);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.add(alinhado(Estilo.rotulo("Comece conectando a um servidor", Estilo.fonte(Font.BOLD, 24f), Estilo.TEXTO)));
        p.add(Box.createVerticalStrut(8));
        p.add(alinhado(Estilo.rotulo(Estilo.html("Cada servidor publica um repositório de métodos de cálculo. "
                + "Conecte a um ou mais para consultar e executar os métodos remotamente.", 420, false),
                Estilo.fonte(Font.PLAIN, 15f), Estilo.SUAVE)));
        p.add(Box.createVerticalStrut(22));
        p.add(alinhado(passo("1", "Informe o IP e a porta do registry", "Ex.: 127.0.0.1 : 1099")));
        p.add(Box.createVerticalStrut(14));
        p.add(alinhado(passo("2", "Escolha um servidor publicado", "A lista vem direto do registry, sem precisar decorar nomes.")));
        p.add(Box.createVerticalStrut(14));
        p.add(alinhado(passo("3", "Escolha um método e execute", "O resultado aparece na hora e fica registrado no log.")));
        p.add(Box.createVerticalStrut(24));
        Estilo.Botao conectar = new Estilo.Botao("Conectar a um servidor",
                new Estilo.Icone(Estilo.Icone.Forma.MAIS, 16, null), Estilo.Botao.Tipo.PRIMARIO).comAltura(44);
        conectar.addActionListener(e -> abrirDialogoConexao());
        JPanel linhaBotao = Estilo.transparente(new FlowLayout(FlowLayout.LEFT, 0, 0));
        linhaBotao.add(conectar);
        p.add(alinhado(linhaBotao));
        return centralizado(p);
    }

    private static JComponent passo(String numero, String titulo, String texto) {
        JPanel linha = Estilo.transparente(new BorderLayout(14, 0));
        JLabel circulo = new JLabel(numero, JLabel.CENTER) {
            private static final long serialVersionUID = 1L;

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = Estilo.suavizar(g);
                g2.setColor(Estilo.AZUL_CLARO);
                g2.fillOval(0, 0, 28, 28);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        circulo.setFont(Estilo.fonte(Font.BOLD, 14f));
        circulo.setForeground(Estilo.AZUL_ESCURO);
        circulo.setPreferredSize(new Dimension(28, 28));
        JPanel coluna = Estilo.transparente(new GridLayout(2, 1, 0, 2));
        coluna.add(Estilo.rotulo(titulo, Estilo.fonte(Font.BOLD, 14f), Estilo.TEXTO));
        coluna.add(Estilo.rotulo(texto, Estilo.fonte(Font.PLAIN, 14f), Estilo.SUAVE));
        JPanel topo = Estilo.transparente(new BorderLayout());
        topo.add(circulo, BorderLayout.NORTH);
        linha.add(topo, BorderLayout.WEST);
        linha.add(coluna, BorderLayout.CENTER);
        return linha;
    }

    private JComponent montarOffline() {
        JPanel p = Estilo.transparente(null);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        JLabel icone = new JLabel(new Estilo.Icone(Estilo.Icone.Forma.ALERTA, 32, Estilo.VERMELHO_TEXTO));
        icone.setAlignmentX(Component.CENTER_ALIGNMENT);
        rotuloOffline.setAlignmentX(Component.CENTER_ALIGNMENT);
        JLabel texto = Estilo.rotulo(Estilo.html("O servidor pode ter sido encerrado ou a rede caiu. "
                + "Tente de novo ou remova-o da lista.", 380, true), Estilo.fonte(Font.PLAIN, 14f), Estilo.SUAVE);
        texto.setAlignmentX(Component.CENTER_ALIGNMENT);
        Estilo.Botao tentar = new Estilo.Botao("Tentar novamente", null, Estilo.Botao.Tipo.SECUNDARIO);
        tentar.addActionListener(e -> carregarRepositorio(listaServidores.getSelectedValue()));
        JPanel linhaBotao = Estilo.transparente(new FlowLayout(FlowLayout.CENTER, 0, 0));
        linhaBotao.add(tentar);
        p.add(icone);
        p.add(Box.createVerticalStrut(12));
        p.add(rotuloOffline);
        p.add(Box.createVerticalStrut(8));
        p.add(texto);
        p.add(Box.createVerticalStrut(16));
        p.add(linhaBotao);
        return centralizado(p);
    }

    private JComponent montarExecucao() {
        // Cartão "nenhum método"
        JLabel dica = Estilo.rotulo(Estilo.html("Escolha um método na lista ao lado para preencher os valores.", 330, false), Estilo.fonte(Font.PLAIN, 14f), Estilo.SUAVE);
        JPanel vazio = Estilo.transparente(new BorderLayout());
        dica.setBorder(new EmptyBorder(16, 0, 0, 0));
        vazio.add(dica, BorderLayout.NORTH);

        // Cartão com o método escolhido
        GridBagConstraints r = new GridBagConstraints();
        r.gridx = 0;
        r.weightx = 1;
        r.fill = GridBagConstraints.HORIZONTAL;
        r.anchor = GridBagConstraints.NORTHWEST;
        r.gridy = 0;
        cartaoResultado.setBorder(new EmptyBorder(14, 16, 14, 16));
        cartaoResultado.add(rotuloTituloResultado, r);
        r.gridy = 1;
        r.insets = new Insets(4, 0, 2, 0);
        cartaoResultado.add(rotuloValorResultado, r);
        r.gridy = 2;
        r.insets = new Insets(0, 0, 0, 0);
        cartaoResultado.add(rotuloExpressao, r);
        cartaoResultado.setVisible(false);

        JPanel metodo = Estilo.transparente(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.gridx = 0;
        g.weightx = 1;
        g.fill = GridBagConstraints.HORIZONTAL;
        g.anchor = GridBagConstraints.NORTHWEST;
        g.gridy = 0;
        g.insets = new Insets(10, 0, 0, 0);
        metodo.add(rotuloAssinatura, g);
        g.gridy = 1;
        g.insets = new Insets(4, 0, 0, 0);
        metodo.add(rotuloDescricao, g);
        g.gridy = 2;
        g.insets = new Insets(16, 0, 0, 0);
        metodo.add(painelParametros, g);
        g.gridy = 3;
        metodo.add(botaoExecutar, g);
        g.gridy = 4;
        g.insets = new Insets(14, 0, 0, 0);
        metodo.add(cartaoResultado, g);
        g.gridy = 5;
        g.weighty = 1;
        metodo.add(Estilo.transparente(new BorderLayout()), g);

        painelExecucao.add(vazio, "vazio");
        painelExecucao.add(metodo, "metodo");

        // Histórico
        painelHistorico.setLayout(new BoxLayout(painelHistorico, BoxLayout.Y_AXIS));
        JPanel historico = Estilo.transparente(new BorderLayout(0, 6));
        historico.add(Estilo.rotuloSecao("ÚLTIMOS RESULTADOS"), BorderLayout.NORTH);
        historico.add(painelHistorico, BorderLayout.CENTER);
        atualizarHistorico();

        Estilo.Cartao cartao = new Estilo.Cartao(new BorderLayout(0, 4), Estilo.PAINEL, Estilo.BORDA, 16);
        cartao.setBorder(new EmptyBorder(20, 20, 16, 20));
        cartao.add(Estilo.rotuloSecao("EXECUTAR MÉTODO REMOTO"), BorderLayout.NORTH);
        cartao.add(painelExecucao, BorderLayout.CENTER);
        cartao.add(historico, BorderLayout.SOUTH);
        cartao.setPreferredSize(new Dimension(390, 10));
        return cartao;
    }

    private JComponent montarRodape() {
        areaLog.setEditable(false);
        areaLog.setFont(Estilo.mono(Font.PLAIN, 12f));
        areaLog.setForeground(Estilo.TEXTO);
        areaLog.setBackground(Estilo.PAINEL);
        areaLog.setBorder(new EmptyBorder(6, 20, 8, 20));
        rolagemLog.setPreferredSize(new Dimension(10, 150));
        rolagemLog.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Estilo.DIVISOR));
        painelLogAberto.add(rolagemLog, BorderLayout.CENTER);
        painelLogAberto.setVisible(false);

        botaoLog.setFont(Estilo.fonte(Font.BOLD, 13f));
        botaoLog.setBorder(new EmptyBorder(0, 10, 0, 10));
        Estilo.Botao botaoLimpar = new Estilo.Botao("Limpar log", null, Estilo.Botao.Tipo.TEXTO).comAltura(30);
        botaoLimpar.setFont(Estilo.fonte(Font.PLAIN, 12f));
        botaoLimpar.setBorder(new EmptyBorder(0, 10, 0, 10));
        botaoLimpar.addActionListener(e -> {
            areaLog.setText("");
            linhasLog = 0;
            rotuloUltimoLog.setText("");
            atualizarBotaoLog();
        });

        JPanel status = Estilo.transparente(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        status.add(botaoLimpar);
        status.add(Box.createHorizontalStrut(6));
        status.add(bolinhaStatus);
        status.add(barraStatus);

        JPanel barra = Estilo.transparente(new BorderLayout(10, 0));
        barra.setBorder(new EmptyBorder(5, 8, 5, 16));
        barra.add(botaoLog, BorderLayout.WEST);
        barra.add(rotuloUltimoLog, BorderLayout.CENTER);
        barra.add(status, BorderLayout.EAST);

        JPanel rodape = new JPanel(new BorderLayout());
        rodape.setBackground(Estilo.PAINEL);
        rodape.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Estilo.BORDA));
        rodape.add(barra, BorderLayout.NORTH);
        rodape.add(painelLogAberto, BorderLayout.CENTER);
        return rodape;
    }

    private static JComponent centralizado(JComponent c) {
        JPanel p = Estilo.transparente(new GridBagLayout());
        p.add(c);
        return p;
    }

    private static JComponent alinhado(JComponent c) {
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        return c;
    }

    private void ligarEventos() {
        botaoConectarServidor.addActionListener(e -> abrirDialogoConexao());
        botaoAtualizar.addActionListener(e -> carregarRepositorio(listaServidores.getSelectedValue()));
        botaoDesconectar.addActionListener(e -> desconectar());
        listaServidores.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                carregarRepositorio(listaServidores.getSelectedValue());
            }
        });
        listaMetodos.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && !ajustandoLista && listaMetodos.getSelectedValue() != null) {
                selecionarMetodo(listaMetodos.getSelectedValue());
            }
        });
        campoBusca.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                filtrar();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                filtrar();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                filtrar();
            }
        });
        campoBusca.addActionListener(e -> buscarPorCodigo());
        botaoExecutar.addActionListener(e -> executar());
        botaoLog.addActionListener(e -> {
            painelLogAberto.setVisible(!painelLogAberto.isVisible());
            atualizarBotaoLog();
            revalidate();
        });
    }

    // ============================ Ações ============================

    private void abrirDialogoConexao() {
        Set<String> conectados = new HashSet<>();
        for (int i = 0; i < modeloServidores.size(); i++) {
            conectados.add(modeloServidores.get(i).getRotulo());
        }
        DialogoConexao d = new DialogoConexao(this, gerenciador, ultimoIp, ultimaPorta, conectados,
                this::adicionarConexao, this::log);
        d.setVisible(true);
        ultimoIp = d.getIp();
        ultimaPorta = d.getPorta();
    }

    /** Conexão pedida pela linha de comando (java ClienteGUI ip porta nome ...). */
    private void conectar(String ip, String portaTexto, String nome) {
        String ipLimpo = ip.trim();
        String nomeLimpo = nome.trim();
        int porta;
        try {
            porta = Integer.parseInt(portaTexto.trim());
            if (porta < 1 || porta > 65535) {
                throw new NumberFormatException();
            }
        } catch (NumberFormatException e) {
            avisar("Porta inválida: " + portaTexto);
            return;
        }
        ultimoIp = ipLimpo;
        ultimaPorta = String.valueOf(porta);
        String destino = nomeLimpo + "@" + ipLimpo + ":" + porta;
        log("Conectando a " + destino + "...");
        emSegundoPlano("Conectando a " + destino + "...",
                () -> gerenciador.conectar(ipLimpo, porta, nomeLimpo),
                this::adicionarConexao,
                erro -> avisar("Não foi possível conectar a " + destino + ":\n" + Invocador.descreverErro(erro)));
    }

    private void adicionarConexao(Conexao conexao) {
        // Reconectar ao mesmo servidor substitui a entrada antiga.
        for (int i = 0; i < modeloServidores.size(); i++) {
            if (modeloServidores.get(i).getRotulo().equals(conexao.getRotulo())) {
                Conexao antiga = modeloServidores.remove(i);
                quantidadeMetodos.remove(antiga);
                semResposta.remove(antiga);
                break;
            }
        }
        modeloServidores.addElement(conexao);
        cartasServidores.show(painelServidores, "lista");
        log("Conectado a " + conexao.getRotulo());
        listaServidores.setSelectedValue(conexao, true);
        atualizarResumo();
    }

    private void desconectar() {
        Conexao c = listaServidores.getSelectedValue();
        if (c == null) {
            return;
        }
        gerenciador.remover(c);
        modeloServidores.removeElement(c);
        quantidadeMetodos.remove(c);
        semResposta.remove(c);
        log("Desconectado de " + c.getRotulo());
        if (!modeloServidores.isEmpty()) {
            listaServidores.setSelectedIndex(0);
        } else {
            cartasServidores.show(painelServidores, "vazio");
            carregarRepositorio(null);
        }
        atualizarResumo();
        atualizarEstado();
    }

    /** Consulta nome, quantidade e lista de métodos do repositório (3 chamadas remotas). */
    private void carregarRepositorio(Conexao c) {
        if (c == null) {
            conexaoDoRepositorio = null;
            todosMetodos = new ArrayList<>();
            mostrarRepositorio(null);
            selecionarMetodo(null);
            atualizarEstado();
            return;
        }
        conexaoDoRepositorio = null;
        selecionarMetodo(null);
        rotuloNomeRepositorio.setText(c.getNome());
        rotuloEnderecoRepositorio.setText(c.getEndereco());
        rotuloQuantidade.setText("");
        cabecalhoRepositorio.setVisible(true);
        cartasRepositorio.show(painelRepositorio, "carregando");
        emSegundoPlano("Consultando o repositório de " + c.getRotulo() + "...",
                () -> new Object[] {
                    c.getStub().getNomeRepositorio(),
                    c.getStub().getQuantidadeMetodos(),
                    c.getStub().listarMetodos()
                },
                r -> {
                    @SuppressWarnings("unchecked")
                    List<DescricaoMetodo> metodos = (List<DescricaoMetodo>) r[2];
                    quantidadeMetodos.put(c, (Integer) r[1]);
                    semResposta.remove(c);
                    atualizarResumo();
                    log(c.getNome() + ": getNomeRepositorio() = " + r[0] + ", getQuantidadeMetodos() = " + r[1]
                            + ", listarMetodos() = " + metodos.size() + " métodos");
                    if (c != listaServidores.getSelectedValue()) {
                        return; // o usuário já escolheu outro servidor
                    }
                    conexaoDoRepositorio = c;
                    todosMetodos = new ArrayList<>(metodos);
                    rotuloNomeRepositorio.setText(String.valueOf(r[0]));
                    rotuloQuantidade.setText(r[1] + " métodos disponíveis");
                    selecionarMetodo(null);
                    campoBusca.setText("");
                    filtrar();
                },
                erro -> {
                    semResposta.add(c);
                    atualizarResumo();
                    if (c != listaServidores.getSelectedValue()) {
                        return;
                    }
                    conexaoDoRepositorio = null;
                    todosMetodos = new ArrayList<>();
                    selecionarMetodo(null);
                    mostrarRepositorio(c);
                });
    }

    /** Mostra boas-vindas (sem servidor), o aviso de servidor fora do ar, ou a lista. */
    private void mostrarRepositorio(Conexao semResposta) {
        if (semResposta == null && modeloServidores.isEmpty()) {
            cabecalhoRepositorio.setVisible(false);
            cartasRepositorio.show(painelRepositorio, "boas-vindas");
        } else if (semResposta != null) {
            cabecalhoRepositorio.setVisible(true);
            rotuloQuantidade.setText("");
            rotuloOffline.setText(semResposta.getNome() + " não respondeu");
            cartasRepositorio.show(painelRepositorio, "offline");
        }
        listaServidores.repaint();
    }

    /** Filtra a lista de métodos pelo texto da busca (nome, descrição ou código). */
    private void filtrar() {
        rotuloErroBusca.setText(" ");
        if (conexaoDoRepositorio == null) {
            return;
        }
        String q = campoBusca.getText().trim().toLowerCase(Locale.ROOT);
        ajustandoLista = true;
        modeloMetodos.clear();
        for (DescricaoMetodo d : todosMetodos) {
            if (q.isEmpty() || d.getNome().toLowerCase(Locale.ROOT).contains(q)
                    || d.getDescricao().toLowerCase(Locale.ROOT).contains(q) || String.valueOf(d.getCodigo()).equals(q)) {
                modeloMetodos.addElement(d);
            }
        }
        if (metodoSelecionado != null) {
            int i = indiceNaLista(metodoSelecionado.getCodigo());
            if (i >= 0) {
                listaMetodos.setSelectedIndex(i);
            }
        }
        ajustandoLista = false;
        if (modeloMetodos.isEmpty()) {
            rotuloNenhumMetodo.setText("Nenhum método com “" + campoBusca.getText().trim() + "” neste servidor.");
            cartasRepositorio.show(painelRepositorio, "nenhum");
        } else {
            cartasRepositorio.show(painelRepositorio, "lista");
        }
    }

    private int indiceNaLista(int codigo) {
        for (int i = 0; i < modeloMetodos.size(); i++) {
            if (modeloMetodos.get(i).getCodigo() == codigo) {
                return i;
            }
        }
        return -1;
    }

    /** Enter na busca com um número: consulta o servidor com buscarMetodo(codigo). */
    private void buscarPorCodigo() {
        Conexao c = conexaoDoRepositorio;
        String texto = campoBusca.getText().trim();
        if (c == null || texto.isEmpty()) {
            return;
        }
        int codigo;
        try {
            codigo = Integer.parseInt(texto);
        } catch (NumberFormatException e) {
            if (modeloMetodos.size() == 1) {
                listaMetodos.setSelectedIndex(0); // Enter no filtro com um só resultado escolhe esse método
            }
            return;
        }
        emSegundoPlano("Buscando método " + codigo + " em " + c.getNome() + "...",
                () -> c.getStub().buscarMetodo(codigo),
                d -> {
                    log(c.getNome() + ": buscarMetodo(" + codigo + ") = " + d.getAssinatura());
                    campoBusca.setText("");
                    selecionarMetodo(d);
                },
                erro -> rotuloErroBusca.setText(Invocador.descreverErro(erro)));
    }

    /** Monta um campo de texto para cada parâmetro do método escolhido. */
    private void selecionarMetodo(DescricaoMetodo d) {
        metodoSelecionado = d;
        painelParametros.removeAll();
        camposParametros.clear();
        cartaoResultado.setVisible(false);
        if (d == null) {
            ajustandoLista = true;
            listaMetodos.clearSelection();
            ajustandoLista = false;
            cartasExecucao.show(painelExecucao, "vazio");
        } else {
            int i = indiceNaLista(d.getCodigo());
            if (i >= 0 && listaMetodos.getSelectedIndex() != i) {
                ajustandoLista = true;
                listaMetodos.setSelectedIndex(i);
                listaMetodos.ensureIndexIsVisible(i);
                ajustandoLista = false;
            }
            rotuloAssinatura.setText(d.getAssinatura());
            rotuloDescricao.setText(Estilo.html(d.getDescricao(), 340, false));
            for (String parametro : d.getParametros()) {
                Estilo.CampoTexto campo = new Estilo.CampoTexto("", "0", null, true);
                campo.setPreferredSize(new Dimension(10, 44));
                campo.addActionListener(e -> botaoExecutar.doClick());
                camposParametros.add(campo);
                JPanel celula = Estilo.transparente(new BorderLayout(0, 6));
                celula.add(Estilo.rotulo(parametro, Estilo.fonte(Font.BOLD, 13f), Estilo.TEXTO_2), BorderLayout.NORTH);
                celula.add(campo, BorderLayout.CENTER);
                painelParametros.add(celula);
            }
            if (camposParametros.size() == 1) {
                painelParametros.add(Estilo.transparente(new BorderLayout())); // ocupa a 2ª coluna
            }
            cartasExecucao.show(painelExecucao, "metodo");
        }
        painelParametros.revalidate();
        painelParametros.repaint();
        atualizarEstado();
        if (!camposParametros.isEmpty()) {
            SwingUtilities.invokeLater(() -> camposParametros.get(0).requestFocusInWindow());
        }
    }

    private void executar() {
        Conexao c = conexaoDoRepositorio;
        DescricaoMetodo d = metodoSelecionado;
        if (c == null || d == null) {
            return;
        }
        Operacao op = Operacao.porCodigo(d.getCodigo());
        if (op == null) {
            mostrarErro("ERRO", "Este cliente não conhece o método de código " + d.getCodigo(), "");
            return;
        }
        double[] valores = new double[camposParametros.size()];
        StringBuilder chamada = new StringBuilder(d.getNome()).append('(');
        for (int i = 0; i < valores.length; i++) {
            try {
                valores[i] = Formatador.ler(camposParametros.get(i).getText());
            } catch (IllegalArgumentException e) {
                mostrarErro("VALOR INVÁLIDO", d.getParametros()[i] + ": " + e.getMessage(), "");
                camposParametros.get(i).requestFocusInWindow();
                return;
            }
            chamada.append(i > 0 ? ", " : "").append(Formatador.formatar(valores[i]));
        }
        chamada.append(')');
        String texto = chamada.toString();

        emSegundoPlano("Executando " + texto + " em " + c.getNome() + "...",
                () -> Invocador.invocar(c.getStub(), op, valores),
                resultado -> {
                    String valor = Formatador.formatar(resultado.getValor());
                    mostrarSucesso(valor, texto);
                    adicionarAoHistorico(texto + " = " + valor, c.getNome(), true);
                    log(c.getNome() + ": " + texto + " = " + valor);
                },
                erro -> {
                    boolean doServidor = erro instanceof OperacaoInvalidaException;
                    mostrarErro(doServidor ? "ERRO DO SERVIDOR" : "ERRO", Invocador.descreverErro(erro), texto);
                    adicionarAoHistorico(texto + ": erro", c.getNome(), false);
                });
    }

    // ============================ Auxiliares ============================

    /**
     * Executa uma chamada remota numa thread de trabalho e trata o resultado
     * (ou o erro) de volta na thread da interface.
     */
    private <T> void emSegundoPlano(String status, Callable<T> tarefa, Consumer<T> aoConcluir,
                                    Consumer<Throwable> aoFalhar) {
        tarefasAtivas++;
        barraStatus.setText(status);
        bolinhaStatus.setCor(Estilo.AMBAR);
        atualizarEstado();
        new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() throws Exception {
                return tarefa.call();
            }

            @Override
            protected void done() {
                tarefasAtivas--;
                if (tarefasAtivas == 0) {
                    barraStatus.setText("Pronto");
                    bolinhaStatus.setCor(Estilo.VERDE);
                }
                try {
                    aoConcluir.accept(get());
                } catch (ExecutionException e) {
                    Throwable causa = e.getCause();
                    log("ERRO em \"" + status.replace("...", "") + "\": " + Invocador.descreverErro(causa));
                    aoFalhar.accept(causa);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                atualizarEstado();
            }
        }.execute();
    }

    /** Habilita ou desabilita os botões conforme o que está selecionado. */
    private void atualizarEstado() {
        boolean livre = tarefasAtivas == 0;
        boolean temServidor = listaServidores.getSelectedValue() != null;
        botaoAtualizar.setEnabled(livre && temServidor);
        botaoDesconectar.setEnabled(livre && temServidor);
        botaoExecutar.setEnabled(livre && conexaoDoRepositorio != null && metodoSelecionado != null);
        botaoExecutar.setText(conexaoDoRepositorio == null ? "Executar" : "Executar em " + conexaoDoRepositorio.getNome());
        setCursor(livre ? Cursor.getDefaultCursor() : Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
    }

    private void atualizarResumo() {
        int total = modeloServidores.size();
        int online = 0;
        for (int i = 0; i < total; i++) {
            if (!semResposta.contains(modeloServidores.get(i))) {
                online++;
            }
        }
        if (total == 0) {
            rotuloResumo.setText("Nenhum servidor conectado");
            bolinhaResumo.setCor(Estilo.CINZA);
        } else {
            rotuloResumo.setText(online + " de " + total + (total == 1 ? " servidor online" : " servidores online"));
            bolinhaResumo.setCor(online == total ? Estilo.VERDE : Estilo.VERMELHO);
        }
        listaServidores.repaint();
    }

    private void mostrarSucesso(String valor, String expressao) {
        cartaoResultado.setCores(Estilo.VERDE_FUNDO, Estilo.VERDE_BORDA);
        rotuloTituloResultado.setText("RESULTADO");
        rotuloTituloResultado.setForeground(Estilo.VERDE_TEXTO);
        rotuloValorResultado.setFont(Estilo.mono(Font.BOLD, valor.length() > 16 ? 20f : 30f));
        rotuloValorResultado.setForeground(Estilo.VERDE_ESCURO);
        rotuloValorResultado.setText(valor);
        rotuloExpressao.setForeground(Estilo.VERDE_TEXTO);
        rotuloExpressao.setText(expressao);
        rotuloExpressao.setVisible(true);
        cartaoResultado.setVisible(true);
        cartaoResultado.revalidate();
    }

    private void mostrarErro(String titulo, String mensagem, String expressao) {
        cartaoResultado.setCores(Estilo.VERMELHO_FUNDO, Estilo.VERMELHO_BORDA);
        rotuloTituloResultado.setText(titulo);
        rotuloTituloResultado.setForeground(Estilo.VERMELHO_TEXTO);
        rotuloValorResultado.setFont(Estilo.fonte(Font.BOLD, 16f));
        rotuloValorResultado.setForeground(Estilo.VERMELHO_ESCURO);
        rotuloValorResultado.setText(Estilo.html(mensagem, 300, false));
        rotuloExpressao.setForeground(Estilo.VERMELHO_TEXTO);
        rotuloExpressao.setText(expressao);
        rotuloExpressao.setVisible(!expressao.isEmpty());
        cartaoResultado.setVisible(true);
        cartaoResultado.revalidate();
    }

    private void adicionarAoHistorico(String texto, String servidor, boolean sucesso) {
        historico.add(0, new String[] {texto, servidor, sucesso ? "ok" : "erro"});
        while (historico.size() > MAX_HISTORICO) {
            historico.remove(historico.size() - 1);
        }
        atualizarHistorico();
    }

    private void atualizarHistorico() {
        painelHistorico.removeAll();
        if (historico.isEmpty()) {
            JLabel nada = Estilo.rotulo("Nenhuma execução ainda.", Estilo.fonte(Font.PLAIN, 13f), Estilo.SUAVE);
            nada.setBorder(new EmptyBorder(6, 0, 2, 0));
            painelHistorico.add(alinhado(nada));
        }
        for (String[] h : historico) {
            JPanel linha = Estilo.transparente(new BorderLayout(8, 0));
            linha.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(1, 0, 0, 0, Estilo.DIVISOR), new EmptyBorder(7, 0, 7, 0)));
            linha.add(Estilo.rotulo(h[0], Estilo.mono(Font.PLAIN, 13f),
                    "ok".equals(h[2]) ? Estilo.TEXTO : Estilo.VERMELHO_TEXTO), BorderLayout.CENTER);
            linha.add(Estilo.rotulo(h[1], Estilo.fonte(Font.PLAIN, 13f), Estilo.SUAVE), BorderLayout.EAST);
            linha.setMaximumSize(new Dimension(Integer.MAX_VALUE, linha.getPreferredSize().height));
            painelHistorico.add(alinhado(linha));
        }
        painelHistorico.revalidate();
        painelHistorico.repaint();
    }

    private void avisar(String mensagem) {
        JOptionPane.showMessageDialog(this, mensagem, "Calculadora RMI", JOptionPane.WARNING_MESSAGE);
    }

    private void log(String mensagem) {
        String linha = "[" + LocalTime.now().format(HORA) + "] " + mensagem;
        areaLog.append(linha + "\n");
        areaLog.setCaretPosition(areaLog.getDocument().getLength());
        linhasLog++;
        rotuloUltimoLog.setText(linha);
        atualizarBotaoLog();
    }

    private void atualizarBotaoLog() {
        boolean aberto = painelLogAberto.isVisible();
        botaoLog.setText("Log de chamadas remotas (" + linhasLog + ")");
        botaoLog.setIcon(new Estilo.Icone(aberto ? Estilo.Icone.Forma.SETA_BAIXO : Estilo.Icone.Forma.SETA_DIREITA, 14, null));
        rotuloUltimoLog.setVisible(!aberto);
        botaoLog.revalidate();
    }

    /** Visual base (Metal, sem negrito) com as fontes do Estilo; o resto é pintado pelos componentes. */
    private static void prepararVisual() {
        try {
            UIManager.put("swing.boldMetal", Boolean.FALSE);
            UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        } catch (Exception e) {
            // mantém o visual padrão
        }
        Font normal = Estilo.fonte(Font.PLAIN, 14f);
        for (String chave : new String[] {"Label.font", "Button.font", "TextField.font", "List.font",
            "OptionPane.messageFont", "OptionPane.buttonFont", "ToolTip.font"}) {
            UIManager.put(chave, normal);
        }
        UIManager.put("Panel.background", Estilo.PAINEL);
        UIManager.put("OptionPane.background", Estilo.PAINEL);
        UIManager.put("List.selectionBackground", Estilo.AZUL_CLARO);
    }

    // ============================ Renderizadores ============================

    /** Cartão de um servidor: bolinha de status, nome, endereço e quantidade de métodos. */
    private final class RenderizadorServidor extends JPanel implements ListCellRenderer<Conexao> {
        private static final long serialVersionUID = 1L;
        private final Estilo.Bolinha bolinha = new Estilo.Bolinha(Estilo.VERDE, 9);
        private final JLabel nome = Estilo.rotulo("", Estilo.fonte(Font.BOLD, 14f), Estilo.TEXTO);
        private final JLabel endereco = Estilo.rotulo("", Estilo.mono(Font.PLAIN, 12f), Estilo.SUAVE);
        private final JLabel detalhe = Estilo.rotulo("", Estilo.fonte(Font.PLAIN, 12f), Estilo.SUAVE);
        private boolean selecionado;

        RenderizadorServidor() {
            super(new BorderLayout(10, 0));
            setOpaque(false);
            setBorder(new EmptyBorder(12, 12, 20, 12));
            JPanel textos = Estilo.transparente(new GridLayout(3, 1, 0, 2));
            textos.add(nome);
            textos.add(endereco);
            textos.add(detalhe);
            JPanel topo = Estilo.transparente(new BorderLayout());
            topo.setBorder(new EmptyBorder(5, 0, 0, 0));
            topo.add(bolinha, BorderLayout.NORTH);
            add(topo, BorderLayout.WEST);
            add(textos, BorderLayout.CENTER);
        }

        @Override
        public Component getListCellRendererComponent(JList<? extends Conexao> lista, Conexao c, int indice,
                                                      boolean sel, boolean foco) {
            selecionado = sel;
            nome.setText(c.getNome());
            endereco.setText(c.getEndereco());
            if (semResposta.contains(c)) {
                bolinha.setCor(Estilo.VERMELHO);
                detalhe.setText("Sem resposta");
                detalhe.setForeground(Estilo.VERMELHO_TEXTO);
            } else {
                Integer qtd = quantidadeMetodos.get(c);
                bolinha.setCor(qtd == null ? Estilo.AMBAR : Estilo.VERDE);
                detalhe.setText(qtd == null ? "Consultando..." : qtd + " métodos");
                detalhe.setForeground(Estilo.SUAVE);
            }
            return this;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = Estilo.suavizar(g);
            RoundRectangle2D forma = new RoundRectangle2D.Double(0.5, 0.5, getWidth() - 1.0, getHeight() - 9.0, 16, 16);
            g2.setColor(selecionado ? Estilo.AZUL_CLARO : Estilo.PAINEL);
            g2.fill(forma);
            g2.setColor(selecionado ? Estilo.AZUL_BORDA : Estilo.BORDA);
            g2.draw(forma);
            g2.dispose();
        }
    }

    /** Linha de um método: código em destaque, assinatura e descrição. */
    private static final class RenderizadorMetodo extends JPanel implements ListCellRenderer<DescricaoMetodo> {
        private static final long serialVersionUID = 1L;
        private final JLabel assinatura = Estilo.rotulo("", Estilo.mono(Font.PLAIN, 14f), Estilo.TEXTO);
        private final JLabel descricao = Estilo.rotulo("", Estilo.fonte(Font.PLAIN, 13f), Estilo.SUAVE);
        private String codigo = "";
        private boolean selecionado;

        RenderizadorMetodo() {
            super(new BorderLayout(14, 0));
            setOpaque(false);
            setBorder(new EmptyBorder(11, 62, 15, 12));
            JPanel textos = Estilo.transparente(new GridLayout(2, 1, 0, 3));
            textos.add(assinatura);
            textos.add(descricao);
            add(textos, BorderLayout.CENTER);
        }

        @Override
        public Component getListCellRendererComponent(JList<? extends DescricaoMetodo> lista, DescricaoMetodo d,
                                                      int indice, boolean sel, boolean foco) {
            selecionado = sel;
            codigo = String.valueOf(d.getCodigo());
            assinatura.setText(d.getAssinatura());
            descricao.setText(d.getDescricao());
            return this;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = Estilo.suavizar(g);
            int h = getHeight() - 4;
            if (selecionado) {
                RoundRectangle2D forma = new RoundRectangle2D.Double(0.5, 0.5, getWidth() - 1.0, h - 1.0, 14, 14);
                g2.setColor(Estilo.AZUL_CLARO);
                g2.fill(forma);
                g2.setColor(Estilo.AZUL_BORDA);
                g2.draw(forma);
            }
            // Selo com o código
            int ySelo = (h - 28) / 2;
            g2.setColor(selecionado ? Estilo.AZUL : Estilo.FUNDO);
            g2.fill(new RoundRectangle2D.Double(12, ySelo, 36, 28, 10, 10));
            g2.setFont(Estilo.mono(Font.BOLD, 13f));
            g2.setColor(selecionado ? Color.WHITE : Estilo.TEXTO_2);
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(codigo, 12 + (36 - fm.stringWidth(codigo)) / 2f, ySelo + (28 - fm.getHeight()) / 2f + fm.getAscent());
            g2.dispose();
        }
    }

    /** Quadrado azul com o ícone da calculadora, no canto do cabeçalho. */
    private static final class Logotipo extends JComponent {
        private static final long serialVersionUID = 1L;
        private final transient Estilo.Icone icone = new Estilo.Icone(Estilo.Icone.Forma.CALCULADORA, 20, Color.WHITE);

        Logotipo() {
            setPreferredSize(new Dimension(34, 34));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = Estilo.suavizar(g);
            g2.setColor(Estilo.AZUL);
            g2.fill(new RoundRectangle2D.Double(0, 0, 34, 34, 10, 10));
            icone.paintIcon(this, g2, 7, 7);
            g2.dispose();
        }
    }
}
