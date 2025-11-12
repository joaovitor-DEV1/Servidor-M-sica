import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpExchange;
import java.io.*;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.util.stream.Collectors;
import java.net.URLDecoder;

public class ServidorHttpSimples {

    private static Connection conexao;

    public static void main(String[] args) throws Exception {
        // Conexão com SQLite (arquivo local)
        try {
            conexao = DriverManager.getConnection("jdbc:sqlite:musicas.db");
            inicializarBanco();
        } catch (SQLException e) {
            e.printStackTrace();
        }

        HttpServer servidor = HttpServer.create(new InetSocketAddress(8080), 0);

        // Página inicial
        servidor.createContext("/", troca -> enviarArquivoHTML(troca, "index.html"));

        // Página de cadastro (GET) e envio (POST)
        servidor.createContext("/cadastro", troca -> {
            String metodo = troca.getRequestMethod();

            if (metodo.equalsIgnoreCase("GET")) {
                enviarArquivoHTML(troca, "cadastro.html");
                return;
            }

            if (metodo.equalsIgnoreCase("POST")) {
                // Lê o corpo da requisição (formulário)
                BufferedReader br = new BufferedReader(
                        new InputStreamReader(troca.getRequestBody(), StandardCharsets.UTF_8));
                String corpo = br.readLine(); // Exemplo: nome=abc&artista=xyz&ano=2020

                // Decodifica e extrai os valores manualmente
                corpo = URLDecoder.decode(corpo, StandardCharsets.UTF_8);

                // Corpo da string url: nome=Ariel Dias&artista=Zeca Pagodinho&ano=2024
                String nome = corpo.substring(corpo.indexOf("nome=") + 5, corpo.indexOf("&artista="));
                String artista = corpo.substring(corpo.indexOf("artista=") + 8, corpo.indexOf("&ano="));
                String anoStr = corpo.substring(corpo.indexOf("ano=") + 4);

                int ano = Integer.parseInt(anoStr);

                inserirMusica(nome, artista, ano);

                String resposta = """
            <html>
              <body>
                <h2>Música cadastrada com sucesso!</h2>
                <a href='/'>Voltar</a>
              </body>
            </html>
            """;

                enviarResposta(troca, resposta);
            }
        });

        // Página de listagem (gera HTML dinâmico)
        servidor.createContext("/listar", troca -> {
            StringBuilder html = new StringBuilder();
            html.append("<html><head><meta charset='UTF-8'><link rel='stylesheet' href='estilo.css'></head><body>");
            html.append("<h2>Lista de Músicas</h2><table border='1'><tr><th>ID</th><th>Nome</th><th>Artista</th><th>Ano</th></tr>");

            try (Statement st = conexao.createStatement();
                 ResultSet rs = st.executeQuery("SELECT * FROM musica")) {
                while (rs.next()) {
                    html.append("<tr><td>").append(rs.getInt("id")).append("</td>")
                            .append("<td>").append(rs.getString("nome")).append("</td>")
                            .append("<td>").append(rs.getString("artista")).append("</td>")
                            .append("<td>").append(rs.getInt("ano")).append("</td></tr>");
                }
            } catch (SQLException e) {
                e.printStackTrace();
            }

            html.append("</table><a href='/'>Voltar</a></body></html>");
            enviarResposta(troca, html.toString());
        });

        // Servir o CSS
        servidor.createContext("/estilo.css", troca -> enviarArquivoCSS(troca, "estilo.css"));

        servidor.start();
        System.out.println("Servidor rodando em http://localhost:8080/");
    }

    // 🔹 Criação da tabela, se ainda não existir
    private static void inicializarBanco() {
        try {
            String sql = "CREATE TABLE IF NOT EXISTS musica (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                    "nome TEXT NOT NULL," +
                    "artista TEXT NOT NULL," +
                    "ano INTEGER NOT NULL)";
            conexao.createStatement().execute(sql);
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    // 🔹 Inserção de música
    private static void inserirMusica(String nome, String artista, int ano) {
        try {
            String sql = "INSERT INTO musica (nome, artista, ano) VALUES (?, ?, ?)";
            try (PreparedStatement ps = conexao.prepareStatement(sql)) {
                ps.setString(1, nome);
                ps.setString(2, artista);
                ps.setInt(3, ano);
                ps.executeUpdate();
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    // 🔹 Envio de arquivos HTML
    private static void enviarArquivoHTML(HttpExchange troca, String caminhoArquivo) throws IOException {
        File arquivo = new File("src/main/java/" + caminhoArquivo);
        System.out.println(arquivo);
        if (!arquivo.exists()) {
            enviarResposta(troca, "<h1>Arquivo não encontrado</h1>");
            return;
        }
        byte[] bytes = java.nio.file.Files.readAllBytes(arquivo.toPath());
        troca.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
        troca.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = troca.getResponseBody()) {
            os.write(bytes);
        }
    }

    // 🔹 Envio do CSS
    private static void enviarArquivoCSS(HttpExchange troca, String caminhoArquivo) throws IOException {
        File arquivo = new File("src/main/java/" + caminhoArquivo);
        byte[] bytes = java.nio.file.Files.readAllBytes(arquivo.toPath());
        troca.getResponseHeaders().set("Content-Type", "text/css; charset=UTF-8");
        troca.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = troca.getResponseBody()) {
            os.write(bytes);
        }
    }

    // 🔹 Envio de respostas HTML simples
    private static void enviarResposta(HttpExchange troca, String resposta) throws IOException {
        byte[] bytes = resposta.getBytes(StandardCharsets.UTF_8);
        troca.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
        troca.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = troca.getResponseBody()) {
            os.write(bytes);
        }
    }
}