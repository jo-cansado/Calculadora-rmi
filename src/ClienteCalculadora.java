import java.io.BufferedReader;
import java.io.Console;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.rmi.RemoteException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Cliente de linha de comando. Conecta a um ou mais processos servidores e
 * permite consultar seus repositórios e executar os métodos remotos.
 *
 * Uso: java ClienteCalculadora [<ip> <porta> <nome>]...
 *      (cada trinca opcional já conecta a um servidor ao iniciar)
 */
public class ClienteCalculadora {

    private final GerenciadorConexoes gerenciador = new GerenciadorConexoes();
    private final BufferedReader entrada;
    private final boolean interativo;
    private Conexao atual;

    private ClienteCalculadora() {
        entrada = new BufferedReader(new InputStreamReader(System.in, Charset.defaultCharset()));
        interativo = entradaEhTerminal();
    }

    public static void main(String[] args) {
        GerenciadorConexoes.configurarTimeouts();
        if (args.length % 3 != 0) {
            System.err.println("Uso: java ClienteCalculadora [<ip> <porta> <nome>]...");
            System.err.println("  Ex.: java ClienteCalculadora 192.168.0.10 1099 Basica 192.168.0.11 1100 Cientifica");
            System.exit(1);
        }
        new ClienteCalculadora().executar(args);
    }

    private void executar(String[] args) {
        System.out.println("=== Cliente da Calculadora RMI ===");
        System.out.println("Digite 'ajuda' para ver os comandos.");
        for (int i = 0; i < args.length; i += 3) {
            processar("conectar " + args[i] + " " + args[i + 1] + " " + args[i + 2]);
        }
        while (true) {
            System.out.print(prompt());
            System.out.flush();
            String linha;
            try {
                linha = entrada.readLine();
            } catch (IOException e) {
                break;
            }
            if (linha == null) {
                System.out.println();
                break;
            }
            if (!interativo) {
                System.out.println(linha); // ecoa o comando quando a entrada vem de arquivo/pipe
            }
            if (!processar(linha)) {
                break;
            }
        }
        System.out.println("Encerrando o cliente.");
    }

    private String prompt() {
        return "calc[" + (atual == null ? "sem servidor" : atual.getNome()) + "]> ";
    }

    /** Executa uma linha de comando. Retorna false quando o usuário pede para sair. */
    private boolean processar(String linha) {
        String texto = linha.trim();
        if (texto.isEmpty() || texto.startsWith("#")) {
            return true;
        }
        List<String> tokens = new ArrayList<>(Arrays.asList(texto.split("\\s+")));
        String comando = tokens.remove(0).toLowerCase();

        try {
            // "@servidor" em qualquer posição escolhe o servidor só para este comando.
            Conexao alvo = null;
            for (int i = 0; i < tokens.size(); i++) {
                if (tokens.get(i).startsWith("@") && tokens.get(i).length() > 1) {
                    alvo = gerenciador.encontrar(tokens.remove(i).substring(1));
                    break;
                }
            }

            switch (comando) {
                case "ajuda": case "help": case "?":
                    ajuda();
                    break;
                case "conectar":
                    conectar(tokens);
                    break;
                case "registry":
                    registry(tokens);
                    break;
                case "servidores":
                    servidores();
                    break;
                case "usar":
                    exigirArgumentos(tokens, 1, "usar <servidor>");
                    atual = gerenciador.encontrar(tokens.get(0));
                    System.out.println("  Servidor atual: " + atual.getRotulo());
                    break;
                case "desconectar":
                    desconectar(tokens);
                    break;
                case "info":
                    info(alvoOuAtual(alvo));
                    break;
                case "listar":
                    listar(alvoOuAtual(alvo));
                    break;
                case "buscar":
                    exigirArgumentos(tokens, 1, "buscar <código>");
                    buscar(alvoOuAtual(alvo), tokens.get(0));
                    break;
                case "exec":
                    if (tokens.isEmpty()) {
                        throw new IllegalArgumentException("uso: exec <código|nome> [valores...]");
                    }
                    executarMetodo(alvoOuAtual(alvo), tokens.remove(0), tokens);
                    break;
                case "sair": case "exit": case "quit":
                    return false;
                default:
                    // Atalho: "potencia 2 10" equivale a "exec potencia 2 10".
                    if (!comando.matches("\\d+") && Operacao.porTexto(comando) != null) {
                        executarMetodo(alvoOuAtual(alvo), comando, tokens);
                    } else {
                        System.out.println("  Comando desconhecido: '" + comando + "'. Digite 'ajuda'.");
                    }
            }
        } catch (RemoteException | OperacaoInvalidaException | IllegalArgumentException
                 | java.rmi.NotBoundException e) {
            String origem = e instanceof OperacaoInvalidaException ? "Erro do servidor: " : "Erro: ";
            System.out.println("  " + origem + Invocador.descreverErro(e));
        }
        return true;
    }

    // ============================ Comandos ============================

    private void ajuda() {
        System.out.println("Comandos:");
        System.out.println("  conectar <ip> <porta> <nome>   conecta a um processo servidor");
        System.out.println("  registry <ip> <porta>          mostra os nomes publicados num registry");
        System.out.println("  servidores                     lista as conexões (* = servidor atual)");
        System.out.println("  usar <servidor>                escolhe o servidor atual (nome ou número)");
        System.out.println("  desconectar [servidor]         remove uma conexão (padrão: a atual)");
        System.out.println("  info                           nome do repositório e número de métodos");
        System.out.println("  listar                         lista os métodos do repositório");
        System.out.println("  buscar <código>                mostra um método e seus parâmetros");
        System.out.println("  exec <código|nome> [valores]   executa um método remoto");
        System.out.println("  <nome do método> [valores]     atalho para exec (ex.: soma 2 3)");
        System.out.println("  sair                           encerra o cliente");
        System.out.println("Acrescente @servidor a info, listar, buscar ou exec para usar outro");
        System.out.println("servidor só naquele comando (ex.: exec 5 2 10 @Cientifica).");
        System.out.println("Sem valores, o exec pergunta cada parâmetro. Decimais: 2.5 ou 2,5.");
    }

    private void conectar(List<String> t) throws RemoteException, java.rmi.NotBoundException {
        exigirArgumentos(t, 3, "conectar <ip> <porta> <nome>");
        int porta = lerPorta(t.get(1));
        System.out.println("  Conectando a " + t.get(2) + " em " + t.get(0) + ":" + porta + "...");
        Conexao c = gerenciador.conectar(t.get(0), porta, t.get(2));
        atual = c;
        int quantidade = c.getStub().getQuantidadeMetodos();
        System.out.println("  Conectado a '" + c.getNome() + "' (" + quantidade + " métodos). Servidor atual: "
                + c.getRotulo());
    }

    private void registry(List<String> t) throws RemoteException {
        exigirArgumentos(t, 2, "registry <ip> <porta>");
        int porta = lerPorta(t.get(1));
        String[] nomes = GerenciadorConexoes.listarRegistry(t.get(0), porta);
        if (nomes.length == 0) {
            System.out.println("  Nenhum nome publicado em " + t.get(0) + ":" + porta);
            return;
        }
        System.out.println("  Nomes publicados em " + t.get(0) + ":" + porta + ":");
        for (String nome : nomes) {
            System.out.println("    - " + nome);
        }
    }

    private void servidores() {
        List<Conexao> lista = gerenciador.listar();
        if (lista.isEmpty()) {
            System.out.println("  Nenhum servidor conectado. Use: conectar <ip> <porta> <nome>");
            return;
        }
        for (int i = 0; i < lista.size(); i++) {
            Conexao c = lista.get(i);
            System.out.printf("  %s %d) %s%n", c == atual ? "*" : " ", i + 1, c.getRotulo());
        }
    }

    private void desconectar(List<String> t) {
        Conexao c = t.isEmpty() ? alvoOuAtual(null) : gerenciador.encontrar(t.get(0));
        gerenciador.remover(c);
        System.out.println("  Desconectado de " + c.getRotulo());
        if (c == atual) {
            List<Conexao> restantes = gerenciador.listar();
            atual = restantes.isEmpty() ? null : restantes.get(0);
            if (atual != null) {
                System.out.println("  Servidor atual: " + atual.getRotulo());
            }
        }
    }

    private void info(Conexao c) throws RemoteException {
        String nome = c.getStub().getNomeRepositorio();
        int quantidade = c.getStub().getQuantidadeMetodos();
        System.out.println("  Repositório : " + nome);
        System.out.println("  Endereço    : " + c.getEndereco());
        System.out.println("  Métodos     : " + quantidade);
    }

    private void listar(Conexao c) throws RemoteException {
        List<DescricaoMetodo> metodos = c.getStub().listarMetodos();
        System.out.println("  Métodos de '" + c.getNome() + "' (" + metodos.size() + "):");
        for (DescricaoMetodo d : metodos) {
            System.out.println("    " + d);
        }
    }

    private void buscar(Conexao c, String codigoTexto) throws RemoteException, OperacaoInvalidaException {
        int codigo = lerCodigo(codigoTexto);
        DescricaoMetodo d = c.getStub().buscarMetodo(codigo);
        System.out.println("  Código     : " + d.getCodigo());
        System.out.println("  Método     : " + d.getAssinatura());
        System.out.println("  Descrição  : " + d.getDescricao());
        System.out.println("  Parâmetros : " + d.getParametros().length + " (" + String.join(", ", d.getParametros()) + ")");
        StringBuilder exemplo = new StringBuilder("exec ").append(d.getCodigo());
        for (String p : d.getParametros()) {
            exemplo.append(" <").append(p).append('>');
        }
        System.out.println("  Para usar  : " + exemplo);
    }

    private void executarMetodo(Conexao c, String metodo, List<String> valoresTexto)
            throws RemoteException, OperacaoInvalidaException {
        Operacao op = Operacao.porTexto(metodo);
        if (op == null) {
            throw new IllegalArgumentException("método desconhecido: '" + metodo + "'. Use 'listar'.");
        }
        // Busca o método no repositório do servidor: confirma que ele existe
        // lá e obtém os nomes dos parâmetros.
        DescricaoMetodo d = c.getStub().buscarMetodo(op.getCodigo());
        String[] parametros = d.getParametros();
        double[] valores = new double[parametros.length];

        if (valoresTexto.isEmpty() && parametros.length > 0) {
            for (int i = 0; i < parametros.length; i++) {
                valores[i] = perguntarValor(parametros[i]);
            }
        } else if (valoresTexto.size() == parametros.length) {
            for (int i = 0; i < parametros.length; i++) {
                valores[i] = Formatador.ler(valoresTexto.get(i));
            }
        } else {
            throw new IllegalArgumentException(d.getAssinatura() + " espera " + parametros.length
                    + " valor(es), mas recebeu " + valoresTexto.size());
        }

        Numero resultado = Invocador.invocar(c.getStub(), op, valores);

        StringBuilder chamada = new StringBuilder(d.getNome()).append('(');
        for (int i = 0; i < valores.length; i++) {
            chamada.append(i > 0 ? ", " : "").append(Formatador.formatar(valores[i]));
        }
        chamada.append(')');
        System.out.println("  " + chamada + " = " + Formatador.formatar(resultado.getValor())
                + "   [" + c.getRotulo() + "]");
    }

    // ============================ Auxiliares ============================

    private double perguntarValor(String parametro) {
        while (true) {
            System.out.print("    " + parametro + " = ");
            System.out.flush();
            String linha;
            try {
                linha = entrada.readLine();
            } catch (IOException e) {
                linha = null;
            }
            if (linha == null) {
                throw new IllegalArgumentException("entrada encerrada antes de informar '" + parametro + "'");
            }
            if (!interativo) {
                System.out.println(linha);
            }
            try {
                return Formatador.ler(linha);
            } catch (IllegalArgumentException e) {
                System.out.println("    " + e.getMessage() + "; tente de novo.");
            }
        }
    }

    private Conexao alvoOuAtual(Conexao alvo) {
        if (alvo != null) {
            return alvo;
        }
        if (atual == null) {
            throw new IllegalArgumentException("nenhum servidor selecionado. Use: conectar <ip> <porta> <nome>");
        }
        return atual;
    }

    private static void exigirArgumentos(List<String> tokens, int quantidade, String uso) {
        if (tokens.size() != quantidade) {
            throw new IllegalArgumentException("uso: " + uso);
        }
    }

    private static int lerPorta(String texto) {
        try {
            int porta = Integer.parseInt(texto);
            if (porta >= 1 && porta <= 65535) {
                return porta;
            }
        } catch (NumberFormatException e) {
            // cai na mensagem abaixo
        }
        throw new IllegalArgumentException("porta inválida: " + texto);
    }

    private static int lerCodigo(String texto) {
        try {
            return Integer.parseInt(texto);
        } catch (NumberFormatException e) {
            Operacao op = Operacao.porTexto(texto);
            if (op != null) {
                return op.getCodigo();
            }
            throw new IllegalArgumentException("código inválido: " + texto);
        }
    }

    /**
     * Diz se a entrada vem de um terminal (usuário digitando) ou de um
     * arquivo/pipe. Usa Console.isTerminal() quando existe (Java 22+).
     */
    private static boolean entradaEhTerminal() {
        Console console = System.console();
        if (console == null) {
            return false;
        }
        try {
            return (Boolean) Console.class.getMethod("isTerminal").invoke(console);
        } catch (ReflectiveOperationException e) {
            return true;
        }
    }
}
