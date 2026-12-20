import java.rmi.server.RemoteServer;
import java.rmi.server.ServerNotActiveException;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Objeto remoto: o repositório de métodos de um processo servidor.
 *
 * O RMI atende cada chamada numa thread própria, então vários clientes podem
 * chamar ao mesmo tempo. A classe não guarda estado mutável além de um
 * contador atômico, por isso é segura para acesso concorrente.
 */
public class CalculadoraImpl implements Calculadora {

    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final String nomeRepositorio;
    private final Set<Operacao> disponiveis;
    private final AtomicLong chamadas = new AtomicLong();

    public CalculadoraImpl(String nomeRepositorio, Set<Operacao> disponiveis) {
        this.nomeRepositorio = nomeRepositorio;
        this.disponiveis = Collections.unmodifiableSet(EnumSet.copyOf(disponiveis));
    }

    // ===================== Consulta ao repositório =====================

    @Override
    public String getNomeRepositorio() {
        registrar("getNomeRepositorio()", nomeRepositorio);
        return nomeRepositorio;
    }

    @Override
    public int getQuantidadeMetodos() {
        registrar("getQuantidadeMetodos()", String.valueOf(disponiveis.size()));
        return disponiveis.size();
    }

    @Override
    public List<DescricaoMetodo> listarMetodos() {
        List<DescricaoMetodo> lista = new ArrayList<>();
        for (Operacao op : disponiveis) {
            lista.add(op.descricao());
        }
        registrar("listarMetodos()", lista.size() + " métodos");
        return lista;
    }

    @Override
    public DescricaoMetodo buscarMetodo(int codigo) throws MetodoIndisponivelException {
        Operacao op = Operacao.porCodigo(codigo);
        if (op == null || !disponiveis.contains(op)) {
            registrar("buscarMetodo(" + codigo + ")", "ERRO: não encontrado");
            throw new MetodoIndisponivelException("de código " + codigo, nomeRepositorio);
        }
        registrar("buscarMetodo(" + codigo + ")", op.descricao().getAssinatura());
        return op.descricao();
    }

    // ========================= Métodos de cálculo =========================

    @Override
    public Numero soma(Numero a, Numero b) throws OperacaoInvalidaException {
        return calcular(Operacao.SOMA, v -> v[0] + v[1], a, b);
    }

    @Override
    public Numero subtrai(Numero a, Numero b) throws OperacaoInvalidaException {
        return calcular(Operacao.SUBTRACAO, v -> v[0] - v[1], a, b);
    }

    @Override
    public Numero multiplica(Numero a, Numero b) throws OperacaoInvalidaException {
        return calcular(Operacao.MULTIPLICACAO, v -> v[0] * v[1], a, b);
    }

    @Override
    public Numero divide(Numero a, Numero b) throws OperacaoInvalidaException {
        return calcular(Operacao.DIVISAO, v -> {
            if (v[1] == 0) {
                throw new DivisaoPorZeroException();
            }
            return v[0] / v[1];
        }, a, b);
    }

    @Override
    public Numero potencia(Numero base, Numero expoente) throws OperacaoInvalidaException {
        return calcular(Operacao.POTENCIA, v -> Math.pow(v[0], v[1]), base, expoente);
    }

    @Override
    public Numero raizQuadrada(Numero x) throws OperacaoInvalidaException {
        return calcular(Operacao.RAIZ_QUADRADA, v -> {
            if (v[0] < 0) {
                throw new OperacaoInvalidaException("não existe raiz quadrada real de número negativo");
            }
            return Math.sqrt(v[0]);
        }, x);
    }

    @Override
    public Numero resto(Numero a, Numero b) throws OperacaoInvalidaException {
        return calcular(Operacao.RESTO, v -> {
            if (v[1] == 0) {
                throw new DivisaoPorZeroException();
            }
            return v[0] % v[1];
        }, a, b);
    }

    @Override
    public Numero fatorial(Numero n) throws OperacaoInvalidaException {
        return calcular(Operacao.FATORIAL, v -> {
            double x = v[0];
            if (x != Math.rint(x) || x < 0 || x > 170) {
                throw new OperacaoInvalidaException("fatorial exige um inteiro entre 0 e 170");
            }
            double resultado = 1;
            for (int i = 2; i <= (int) x; i++) {
                resultado *= i;
            }
            return resultado;
        }, n);
    }

    @Override
    public Numero porcentagem(Numero valor, Numero percentual) throws OperacaoInvalidaException {
        return calcular(Operacao.PORCENTAGEM, v -> v[0] * v[1] / 100.0, valor, percentual);
    }

    @Override
    public Numero aleatorio(Numero min, Numero max) throws OperacaoInvalidaException {
        return calcular(Operacao.ALEATORIO, v -> {
            if (Math.abs(v[0]) > 1e15 || Math.abs(v[1]) > 1e15) {
                throw new OperacaoInvalidaException("min e max devem estar entre -10^15 e 10^15");
            }
            long menor = (long) Math.ceil(v[0]);
            long maior = (long) Math.floor(v[1]);
            if (menor > maior) {
                throw new OperacaoInvalidaException("não há inteiro entre min e max (min deve ser <= max)");
            }
            return ThreadLocalRandom.current().nextLong(menor, maior + 1);
        }, min, max);
    }

    @Override
    public Numero logaritmo(Numero x, Numero base) throws OperacaoInvalidaException {
        return calcular(Operacao.LOGARITMO, v -> {
            if (v[0] <= 0) {
                throw new OperacaoInvalidaException("logaritmo exige x > 0");
            }
            if (v[1] <= 0 || v[1] == 1) {
                throw new OperacaoInvalidaException("logaritmo exige base > 0 e diferente de 1");
            }
            return Math.log(v[0]) / Math.log(v[1]);
        }, x, base);
    }

    @Override
    public Numero valorAbsoluto(Numero x) throws OperacaoInvalidaException {
        return calcular(Operacao.VALOR_ABSOLUTO, v -> Math.abs(v[0]), x);
    }

    // ============================ Auxiliares ============================

    /** Corpo de uma operação: recebe os valores e devolve o resultado. */
    private interface Calculo {
        double aplicar(double[] valores) throws OperacaoInvalidaException;
    }

    /**
     * Passos comuns a toda operação: confere se ela está no repositório,
     * valida os parâmetros, calcula, valida o resultado e registra no console.
     */
    private Numero calcular(Operacao op, Calculo calculo, Numero... parametros)
            throws OperacaoInvalidaException {
        double[] valores = new double[parametros.length];
        StringBuilder chamada = new StringBuilder(op.getNomeMetodo()).append('(');
        for (int i = 0; i < parametros.length; i++) {
            if (parametros[i] == null) {
                chamada.append("null");
            } else {
                valores[i] = parametros[i].getValor();
                chamada.append(Formatador.formatar(valores[i]));
            }
            if (i < parametros.length - 1) {
                chamada.append(", ");
            }
        }
        chamada.append(')');

        try {
            if (!disponiveis.contains(op)) {
                throw new MetodoIndisponivelException(op.getNomeMetodo(), nomeRepositorio);
            }
            for (int i = 0; i < parametros.length; i++) {
                if (parametros[i] == null || Double.isNaN(valores[i]) || Double.isInfinite(valores[i])) {
                    throw new OperacaoInvalidaException("parâmetro " + (i + 1) + " inválido");
                }
            }
            double resultado = calculo.aplicar(valores);
            if (Double.isNaN(resultado)) {
                throw new OperacaoInvalidaException("resultado indefinido para esses valores");
            }
            if (Double.isInfinite(resultado)) {
                throw new OperacaoInvalidaException("resultado grande demais para ser representado");
            }
            registrar(chamada.toString(), Formatador.formatar(resultado));
            return new NumeroImpl(resultado);
        } catch (OperacaoInvalidaException e) {
            registrar(chamada.toString(), "ERRO: " + e.getMessage());
            throw e;
        }
    }

    private void registrar(String chamada, String resultado) {
        String cliente;
        try {
            cliente = RemoteServer.getClientHost();
        } catch (ServerNotActiveException e) {
            cliente = "local";
        }
        System.out.printf("[%s] #%d %s -> %s  (cliente %s)%n",
                LocalTime.now().format(HORA), chamadas.incrementAndGet(), chamada, resultado, cliente);
    }
}
