package servlets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.PrintWriter;
import java.io.StringWriter;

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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

/**
 * Testes da pagina "Sobre" (/about).
 *
 * <p>Os mesmos testes rodam no codigo legado e no refatorado. Por isso nao
 * usam nada que so existe na versao nova (ex.: a classe Views): os caminhos
 * das JSPs aparecem como texto.</p>
 *
 * <p>O servlet e testado sem Tomcat: request, response, sessao e dispatcher
 * sao objetos falsos (mocks) do Mockito.</p>
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT) // as duas versoes usam mocks diferentes
class AboutServletTest {

    private static final String ABOUT_JSP = "/WEB-INF/views/about.jsp";
    private static final String LOGIN_REQUIRED_JSP = "/WEB-INF/views/login-required.jsp";

    @Mock
    private HttpServletRequest req;
    @Mock
    private HttpServletResponse res;
    @Mock
    private HttpSession session;
    @Mock
    private RequestDispatcher dispatcher;

    /** Guarda tudo o que o servlet escrever direto na resposta. */
    private final StringWriter output = new StringWriter();

    private final AboutServlet servlet = new AboutServlet();

    @BeforeEach
    void setUp() throws Exception {
        when(req.getMethod()).thenReturn("GET");
        when(req.getSession()).thenReturn(session);
        when(req.getRequestDispatcher(anyString())).thenReturn(dispatcher);
        when(res.getWriter()).thenReturn(new PrintWriter(output, true));
    }

    /** Simula o usuario logado: StoreUtil.isLoggedIn le o atributo com o nome do papel. */
    private void logarComo(String papel) {
        when(session.getAttribute(papel)).thenReturn("usuario-de-teste");
    }

    /** Chama o servlet como o Tomcat faria (metodo publico de HttpServlet). */
    private void executar() throws Exception {
        servlet.service((ServletRequest) req, (ServletResponse) res);
    }

    @ParameterizedTest(name = "{0} logado -> forward para about.jsp com menu \"{1}\"")
    @CsvSource({ "CUSTOMER, customer", "SELLER, seller" })
    @DisplayName("Usuario logado ve a pagina Sobre via JSP, com o menu do seu perfil")
    void usuarioLogadoEncaminhaParaAboutJsp(String papel, String menuEsperado) throws Exception {
        logarComo(papel);

        executar();

        verify(req).setAttribute("navType", menuEsperado);
        verify(req).setAttribute("activeTab", "about");
        verify(req).getRequestDispatcher(ABOUT_JSP);
        verify(dispatcher).forward(req, res);
    }

    @Test
    @DisplayName("Visitante nao logado e encaminhado para a pagina de login obrigatorio")
    void visitanteEncaminhaParaLoginRequired() throws Exception {
        executar();

        verify(req).setAttribute("navType", "public");
        verify(req).getRequestDispatcher(LOGIN_REQUIRED_JSP);
        verify(dispatcher).forward(req, res);
    }

    @Test
    @DisplayName("Servlet nao escreve HTML na resposta (o HTML fica na JSP)")
    void servletNaoEscreveHtml() throws Exception {
        logarComo("CUSTOMER");

        executar();

        assertEquals("", output.toString(),
                "O servlet escreveu HTML direto na resposta (deveria so encaminhar para a JSP)");
    }
}
