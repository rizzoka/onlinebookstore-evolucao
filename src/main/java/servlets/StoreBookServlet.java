package servlets;

import java.io.IOException;
import java.io.PrintWriter;
import java.util.List;

import javax.servlet.RequestDispatcher;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import com.bittercode.constant.Views;
import com.bittercode.model.Book;
import com.bittercode.model.UserRole;
import com.bittercode.service.BookService;
import com.bittercode.service.impl.BookServiceImpl;
import com.bittercode.util.StoreUtil;

/**
 * Pagina inicial do vendedor (/storebooks): lista os livros da loja.
 *
 * <p>O servlet apenas coordena: busca os livros no servico, coloca a lista na
 * requisicao e encaminha (forward) para a JSP. Todo o HTML fica em
 * {@code store-books.jsp}.</p>
 */
public class StoreBookServlet extends HttpServlet {

    /**
     * Servico de livros. Visivel no pacote (sem private) para que os testes
     * possam troca-lo por um mock, sem precisar de banco ("costura").
     */
    BookService bookService = new BookServiceImpl();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse res) throws ServletException, IOException {
        if (!StoreUtil.isLoggedIn(UserRole.SELLER, req.getSession())) {
            // Mantido igual ao legado: essa checagem se repete em varios
            // servlets e sera unificada depois (ex.: um Filter de autenticacao)
            res.setContentType("text/html");
            PrintWriter pw = res.getWriter();
            RequestDispatcher rd = req.getRequestDispatcher("SellerLogin.html");
            rd.include(req, res);
            pw.println("<table class=\"tab\"><tr><td>Please Login First to Continue!!</td></tr></table>");
            return;
        }

        // Sem try/catch: se o banco falhar, a StoreException sobe e o
        // ErrorHandlerServlet mostra a pagina de erro (antes era engolida)
        List<Book> books = bookService.getAllBooks();

        req.setAttribute("books", books);
        req.setAttribute("navType", "seller");
        req.setAttribute("activeTab", "storebooks");
        req.getRequestDispatcher(Views.SELLER_STORE_BOOKS).forward(req, res);
    }
}
