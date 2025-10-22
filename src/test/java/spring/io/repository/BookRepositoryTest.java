package spring.io.repository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import spring.io.entity.Book;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;


@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class BookRepositoryTest {

    @Autowired
    private BookRepository bookRepository;

    @Test
    void searchBooks() {
        List<Book> books = bookRepository.searchBooks("algorithms");
        assertFalse(books.isEmpty());
        for (Book book : books) {
            System.out.println(">> Book Title: " + book.getTitle());
        }
    }
}