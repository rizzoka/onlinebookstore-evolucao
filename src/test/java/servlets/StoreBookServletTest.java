package servlets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import javax.servlet.RequestDispatcher;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import com.bittercode.constant.ResponseCode;
import com.bittercode.model.Book;
import com.bittercode.model.StoreException;
import com.bittercode.service.BookService;

/**
 * Testes da pagina inicial do vendedor (/storebooks), que lista os livros
 * da loja.
 *
 * <p>Os mesmos testes rodam no codigo legado e no refatorado. O servico de
 * livros e trocado por um mock pelo campo {@code bookService}, que ja existe
 * no legado (uma "costura", segundo Feathers): assim os testes nao precisam
 * de banco de dados.</p>
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT) // as duas versoes usam mocks diferentes
class StoreBookServletTest {

    private static final String STORE_BOOKS_JSP = "/WEB-INF/views/seller/store-books.jsp";

    @Mock
    private HttpServletRequest req;
    @Mock
    private HttpServletResponse res;
    @Mock
    private HttpSession session;
    @Mock
    private RequestDispatcher dispatcher;
    @Mock
    private BookService bookService;

    /** Guarda tudo o que o servlet escrever direto na resposta. */
    private final StringWriter output = new StringWriter();

    private final StoreBookServlet servlet = new StoreBookServlet();

    @BeforeEach
    void setUp() throws Exception {
        servlet.bookService = bookService; // troca o acesso ao banco pelo mock
        when(req.getMethod()).thenReturn("GET");
        when(req.getSession()).thenReturn(session);
        when(req.getRequestDispatcher(anyString())).thenReturn(dispatcher);
        when(res.getWriter()).thenReturn(new PrintWriter(output, true));
    }

    /** Simula o vendedor logado: StoreUtil.isLoggedIn le o atributo "SELLER". */
    private void logarComoVendedor() {
        when(session.getAttribute("SELLER")).thenReturn("vendedor-de-teste");
    }

    /** Chama o servlet como o Tomcat faria (metodo publico de HttpServlet). */
    private void executar() throws Exception {
        servlet.service((ServletRequest) req, (ServletResponse) res);
    }

    @Test
    @DisplayName("Vendedor logado: a lista de livros e encaminhada para store-books.jsp")
    void vendedorLogadoEncaminhaParaStoreBooksJsp() throws Exception {
        List<Book> livros = Arrays.asList(
                new Book("B001", "Codigo Limpo", "Robert C. Martin", 120.0, 5),
                new Book("B002", "Refatoracao", "Martin Fowler", 150.0, 3));
        when(bookService.getAllBooks()).thenReturn(livros);
        logarComoVendedor();

        executar();

        verify(req).setAttribute("books", livros);
        verify(req).setAttribute("navType", "seller");
        verify(req).setAttribute("activeTab", "storebooks");
        verify(req).getRequestDispatcher(STORE_BOOKS_JSP);
        verify(dispatcher).forward(req, res);
    }

    @Test
    @DisplayName("Servlet nao monta a tabela de livros em HTML (o HTML fica na JSP)")
    void servletNaoEscreveHtml() throws Exception {
        when(bookService.getAllBooks()).thenReturn(Collections.singletonList(
                new Book("B001", "Codigo Limpo", "Robert C. Martin", 120.0, 5)));
        logarComoVendedor();

        executar();

        assertEquals("", output.toString(),
                "O servlet escreveu HTML direto na resposta (deveria so encaminhar para a JSP)");
    }

    @Test
    @DisplayName("Livro com <script> no nome nao e escrito sem escape pelo servlet (XSS)")
    void livroComScriptNaoSaiSemEscape() throws Exception {
        when(bookService.getAllBooks()).thenReturn(Collections.singletonList(
                new Book("B666", "<script>alert('xss')</script>", "Autor", 10.0, 1)));
        logarComoVendedor();

        executar();

        assertFalse(output.toString().contains("<script>alert('xss')</script>"),
                "O servlet escreveu o nome do livro sem escape na resposta:\n" + output);
    }

    @Test
    @DisplayName("Loja sem livros: a JSP recebe a lista vazia (e mostra o aviso)")
    void lojaSemLivrosEncaminhaListaVazia() throws Exception {
        List<Book> nenhumLivro = Collections.emptyList();
        when(bookService.getAllBooks()).thenReturn(nenhumLivro);
        logarComoVendedor();

        executar();

        verify(req).setAttribute("books", nenhumLivro);
        verify(dispatcher).forward(req, res);
    }

    @Test
    @DisplayName("Erro no banco nao e engolido: sobe para a pagina de erro (/error)")
    void erroNoBancoNaoEEngolido() throws Exception {
        when(bookService.getAllBooks())
                .thenThrow(new StoreException(ResponseCode.DATABASE_CONNECTION_FAILURE));
        logarComoVendedor();

        assertThrows(StoreException.class, this::executar,
                "A excecao do banco foi engolida: o vendedor recebe uma pagina incompleta e nenhum erro");
    }

    @Test
    @DisplayName("Visitante nao logado continua vendo o login do vendedor (comportamento preservado)")
    void visitanteContinuaIndoParaLoginDoVendedor() throws Exception {
        executar();

        verify(req).getRequestDispatcher("SellerLogin.html");
        verify(dispatcher).include(req, res);
        assertTrue(output.toString().contains("Please Login First to Continue!!"),
                "A mensagem de login obrigatorio nao foi exibida");
    }
}
