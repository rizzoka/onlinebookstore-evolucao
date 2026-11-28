package servlets;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import javax.servlet.RequestDispatcher;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

import org.junit.jupiter.api.AfterEach;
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

import com.bittercode.constant.ResponseCode;
import com.bittercode.model.StoreException;

/**
 * Testes da pagina de erro (/error), para onde o web.xml encaminha os erros
 * 404, 405 e qualquer excecao nao tratada.
 *
 * <p>Os mesmos testes rodam no codigo legado e no refatorado. Por isso nao
 * usam nada que so existe na versao nova (ex.: a classe Views).</p>
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT) // as duas versoes usam mocks diferentes
class ErrorHandlerServletTest {

    private static final String ERROR_JSP = "/WEB-INF/views/error.jsp";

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

    /** Guarda o que o servlet registrar no log (java.util.logging). */
    private final List<LogRecord> logs = new ArrayList<>();
    private final Logger logger = Logger.getLogger("servlets.ErrorHandlerServlet");
    private final Handler capturaDeLog = new Handler() {
        @Override
        public void publish(LogRecord record) {
            logs.add(record);
        }

        @Override
        public void flush() {
        }

        @Override
        public void close() {
        }
    };

    private final ErrorHandlerServlet servlet = new ErrorHandlerServlet();

    @BeforeEach
    void setUp() throws Exception {
        when(req.getMethod()).thenReturn("GET");
        when(req.getProtocol()).thenReturn("HTTP/1.1");
        when(req.getSession()).thenReturn(session);
        when(req.getRequestDispatcher(anyString())).thenReturn(dispatcher);
        when(res.getWriter()).thenReturn(new PrintWriter(output, true));
        when(req.getAttribute(RequestDispatcher.ERROR_REQUEST_URI)).thenReturn("/naoexiste");
        logger.addHandler(capturaDeLog);
    }

    @AfterEach
    void tearDown() {
        logger.removeHandler(capturaDeLog);
    }

    /** Simula o erro que o Tomcat encaminha para /error. */
    private void simularErro(int statusCode, Throwable excecao) {
        when(req.getAttribute(RequestDispatcher.ERROR_STATUS_CODE)).thenReturn(statusCode);
        when(req.getAttribute(RequestDispatcher.ERROR_EXCEPTION)).thenReturn(excecao);
    }

    /** Simula o usuario logado: StoreUtil.isLoggedIn le o atributo com o nome do papel. */
    private void logarComo(String papel) {
        when(session.getAttribute(papel)).thenReturn("usuario-de-teste");
    }

    /** Chama o servlet como o Tomcat faria (metodo publico de HttpServlet). */
    private void executar() throws Exception {
        servlet.service((ServletRequest) req, (ServletResponse) res);
    }

    @Test
    @DisplayName("Erro 404 e encaminhado para error.jsp com codigo e mensagem do ResponseCode")
    void erro404EncaminhaParaErrorJsp() throws Exception {
        simularErro(404, null);

        executar();

        verify(req).setAttribute("errorCode", "PAGE_NOT_FOUND");
        verify(req).setAttribute("errorMessage", ResponseCode.PAGE_NOT_FOUND.getMessage());
        verify(req).getRequestDispatcher(ERROR_JSP);
        verify(dispatcher).forward(req, res);
    }

    @Test
    @DisplayName("StoreException: a pagina usa o codigo e a mensagem da propria excecao")
    void storeExceptionUsaCodigoEMensagemDaExcecao() throws Exception {
        simularErro(500, new StoreException(ResponseCode.DATABASE_CONNECTION_FAILURE));

        executar();

        verify(req).setAttribute("errorCode", "DATABASE_CONNECTION_FAILURE");
        verify(req).setAttribute("errorMessage", ResponseCode.DATABASE_CONNECTION_FAILURE.getMessage());
        verify(dispatcher).forward(req, res);
    }

    @Test
    @DisplayName("Mensagem com <script> nao e escrita sem escape pelo servlet (XSS)")
    void mensagemComScriptNaoSaiSemEscape() throws Exception {
        simularErro(400, new StoreException("BAD_REQUEST", "<script>alert('xss')</script>"));

        executar();

        assertFalse(output.toString().contains("<script>alert('xss')</script>"),
                "O servlet escreveu a mensagem sem escape na resposta:\n" + output);
    }

    @Test
    @DisplayName("Erro sem excecao (ex.: 404) e registrado no log do servidor")
    void erroERegistradoNoLog() throws Exception {
        simularErro(404, null);

        executar();

        assertTrue(logs.stream().anyMatch(r -> r.getLevel().intValue() >= Level.WARNING.intValue()
                && r.getMessage().contains("404")),
                "Nenhum registro de log com nivel WARNING ou maior contendo o codigo 404");
    }

    @Test
    @DisplayName("Excecao inesperada e registrada no log com o stack trace")
    void excecaoInesperadaRegistradaComStackTrace() throws Exception {
        IllegalStateException excecao = new IllegalStateException("falha inesperada");
        simularErro(500, excecao);

        executar();

        assertTrue(logs.stream().anyMatch(r -> r.getThrown() == excecao),
                "A excecao nao foi registrada no log (o erro sumiu sem deixar rastro)");
        LogRecord registro = logs.stream().filter(r -> r.getThrown() == excecao).findFirst().get();
        assertSame(Level.SEVERE, registro.getLevel());
    }

    @ParameterizedTest(name = "{0} -> menu \"{1}\"")
    @CsvSource({ "CUSTOMER, customer", "SELLER, seller", "VISITANTE, public" })
    @DisplayName("A pagina de erro mostra o menu de acordo com quem esta logado")
    void menuDeAcordoComOPerfil(String papel, String menuEsperado) throws Exception {
        simularErro(404, null);
        logarComo(papel); // "VISITANTE" nao corresponde a nenhum papel: ninguem logado

        executar();

        verify(req).setAttribute("navType", menuEsperado);
        verify(req).setAttribute("activeTab", "home");
    }

    @Test
    @DisplayName("Erro vindo de um POST tambem e tratado (nao vira um novo erro 405)")
    void erroDeUmPostTambemETratado() throws Exception {
        when(req.getMethod()).thenReturn("POST");
        simularErro(404, null);

        executar();

        verify(res, never()).sendError(anyInt());
        verify(res, never()).sendError(anyInt(), anyString());
    }

    @Test
    @DisplayName("Se a resposta ja foi enviada, usa include (forward nao e mais possivel)")
    void respostaJaEnviadaUsaInclude() throws Exception {
        when(res.isCommitted()).thenReturn(true);
        simularErro(500, new IllegalStateException("erro no meio da pagina"));

        executar();

        verify(req).getRequestDispatcher(ERROR_JSP);
        verify(dispatcher).include(req, res);
        verify(dispatcher, never()).forward(req, res);
    }
}
