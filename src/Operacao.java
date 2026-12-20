import java.util.Locale;

/**
 * Catálogo de todas as operações remotas de cálculo, cada uma com um código
 * fixo. Servidor e clientes usam este mesmo catálogo: o servidor para montar
 * o repositório que publica, os clientes para saber qual método remoto chamar.
 */
public enum Operacao {
    SOMA(1, "soma", "Soma a + b", "a", "b"),
    SUBTRACAO(2, "subtrai", "Subtrai a - b", "a", "b"),
    MULTIPLICACAO(3, "multiplica", "Multiplica a * b", "a", "b"),
    DIVISAO(4, "divide", "Divide a / b", "a", "b"),
    POTENCIA(5, "potencia", "Eleva a base ao expoente", "base", "expoente"),
    RAIZ_QUADRADA(6, "raizQuadrada", "Raiz quadrada de x", "x"),
    RESTO(7, "resto", "Resto da divisão de a por b", "a", "b"),
    FATORIAL(8, "fatorial", "Fatorial de n (inteiro de 0 a 170)", "n"),
    PORCENTAGEM(9, "porcentagem", "Calcula percentual% de valor", "valor", "percentual"),
    ALEATORIO(10, "aleatorio", "Inteiro aleatório entre min e max (inclusive)", "min", "max"),
    LOGARITMO(11, "logaritmo", "Logaritmo de x na base informada", "x", "base"),
    VALOR_ABSOLUTO(12, "valorAbsoluto", "Valor absoluto (módulo) de x", "x");

    private final int codigo;
    private final String nomeMetodo;
    private final String descricao;
    private final String[] parametros;

    Operacao(int codigo, String nomeMetodo, String descricao, String... parametros) {
        this.codigo = codigo;
        this.nomeMetodo = nomeMetodo;
        this.descricao = descricao;
        this.parametros = parametros;
    }

    public int getCodigo() {
        return codigo;
    }

    public String getNomeMetodo() {
        return nomeMetodo;
    }

    public int getQuantidadeParametros() {
        return parametros.length;
    }

    public DescricaoMetodo descricao() {
        return new DescricaoMetodo(codigo, nomeMetodo, descricao, parametros);
    }

    /** Retorna a operação com o código informado, ou null se não houver. */
    public static Operacao porCodigo(int codigo) {
        for (Operacao op : values()) {
            if (op.codigo == codigo) {
                return op;
            }
        }
        return null;
    }

    /** Aceita o código ("5") ou o nome do método ("potencia"), sem diferenciar maiúsculas. */
    public static Operacao porTexto(String texto) {
        String t = texto.trim();
        try {
            return porCodigo(Integer.parseInt(t));
        } catch (NumberFormatException e) {
            String minusculo = t.toLowerCase(Locale.ROOT);
            for (Operacao op : values()) {
                if (op.nomeMetodo.toLowerCase(Locale.ROOT).equals(minusculo)) {
                    return op;
                }
            }
            return null;
        }
    }
}
