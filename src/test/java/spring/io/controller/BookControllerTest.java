package spring.io.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.ResponseEntity;
import spring.io.entity.Book;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class BookControllerTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    public void searchBooks() {
        String searchTerm = "Algorithms";
        String url = "http://localhost/books/search?searchTerm={searchTerm}";
        ResponseEntity<Book[]> response = restTemplate.getForEntity(
                url,
                Book[].class,
                searchTerm
        );
        assertEquals(org.springframework.http.HttpStatus.OK, response.getStatusCode());
        Book[] books = response.getBody();
        assertNotNull(books);
        assertTrue(books.length > 0);
        for(Book book : books) {
            System.out.println(">> Book Title: " + book.getTitle());
        }

    }

}