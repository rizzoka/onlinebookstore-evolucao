<%@ page isELIgnored="false" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%-- Pagina inicial do vendedor: livros da loja. Preparada pelo StoreBookServlet,
     que define:
       navType   -> "seller"
       activeTab -> "storebooks"
       books     -> lista de livros (List<Book>)
     <c:out> escapa nome/autor vindos do banco (< vira &lt;), evitando XSS. --%>
<jsp:include page="/WEB-INF/views/fragments/header-${navType}.jsp" />

	<div class="container">
		<div id="topmid" style="background-color: grey">Books Available In the Store</div>
		<table class="table table-hover" style="background-color: white">
			<thead>
				<tr style="background-color: black; color: white;">
					<th scope="col">BookId</th>
					<th scope="col">Name</th>
					<th scope="col">Author</th>
					<th scope="col">Price</th>
					<th scope="col">Quantity</th>
					<th scope="col">Action</th>
				</tr>
			</thead>
			<tbody>
				<c:if test="${empty books}">
					<tr style="background-color: green">
						<th scope="row" colspan="6" style="color: yellow; text-align: center;">
							No Books Available in the store</th>
					</tr>
				</c:if>
				<c:forEach var="book" items="${books}">
					<tr>
						<th scope="row"><c:out value="${book.barcode}" /></th>
						<td><c:out value="${book.name}" /></td>
						<td><c:out value="${book.author}" /></td>
						<td><span>&#8377;</span> <c:out value="${book.price}" /></td>
						<td><c:out value="${book.quantity}" /></td>
						<td>
							<form method="post" action="updatebook">
								<input type="hidden" name="bookId" value="<c:out value='${book.barcode}' />" />
								<button type="submit" class="btn btn-success">Update</button>
							</form>
						</td>
					</tr>
				</c:forEach>
			</tbody>
		</table>
	</div>

<%@ include file="/WEB-INF/views/fragments/footer.jspf" %>
