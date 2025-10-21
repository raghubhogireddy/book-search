package spring.io.utility;

import com.opencsv.CSVParser;
import com.opencsv.CSVParserBuilder;
import com.opencsv.CSVReader;
import com.opencsv.CSVReaderBuilder;
import com.opencsv.exceptions.CsvValidationException;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.*;
import java.sql.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;


@Component
public class DBImporter implements CommandLineRunner {

    private static final Logger LOGGER = Logger.getLogger(DBImporter.class.getName());
    private static final String CSV_URL = "https://gist.github.com/hhimanshu/d55d17b51e0a46a37b739d0f3d3e3c74/raw/5b9027cf7b1641546c1948caffeaa44129b7db63/books.csv";
    private static final String DB_URL = "jdbc:postgresql://localhost:5432/library";
    private static final String DB_USER = "admin";
    private static final String DB_PASSWORD = "admin123";

    public void init() {
        try {
            InputStream inputStream = downloadCsv();
            LOGGER.info("-- downloaded csv data --");
            List<String[]> records = parseCsv(inputStream);
            LOGGER.info("--- parsed csv records ---");
            insertData(records);
            LOGGER.info("--- DB insertion is completed ---");
        } catch (IOException | SQLException e) {
            LOGGER.log(Level.SEVERE, "An error occurred while inserting records to DB: ", e);
        }
    }

    private List<String[]> parseCsv(InputStream inputStream) throws IOException {
        List<String[]> records = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream))) {
            CSVParser csvParser = new CSVParserBuilder()
                    .withSeparator(',').build();
            CSVReader csvReader = new CSVReaderBuilder(reader)
                    .withCSVParser(csvParser).build();
            String[] nextLine;
            while ((nextLine = csvReader.readNext()) != null) {
                records.add(nextLine);
            }
            csvReader.close();
            return records;
        } catch (CsvValidationException e) {
            throw new RuntimeException(e);
        }
    }

    private InputStream downloadCsv() throws IOException {
        URI uri = URI.create(CSV_URL);
        URL url = uri.toURL();
        HttpURLConnection urlConnection = (HttpURLConnection) url.openConnection();
        return urlConnection.getInputStream();
    }

    private void insertData(List<String[]> records) throws SQLException {
        Connection connection = DriverManager.getConnection(DB_URL, DB_USER, DB_PASSWORD);
        String insertAuthorSQL = "INSERT INTO authors (name) VALUES (?) ON CONFLICT (name) DO NOTHING RETURNING author_id";
        String selectAuthorSQL = "SELECT author_id FROM authors WHERE name = ?";
        String insertBookSQL = "INSERT INTO books (title, rating, description, language, isbn, book_format, edition, pages, publisher, publish_date, first_publish_date, liked_percent, price) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING book_id";
        String insertBookAuthorSQL = "INSERT INTO books_authors (book_id, author_id) VALUES (?, ?)";

        connection.setAutoCommit(false);
        try (PreparedStatement authorStmt = connection.prepareStatement(insertAuthorSQL);
             PreparedStatement selectAuthorStmt = connection.prepareStatement(selectAuthorSQL);
             PreparedStatement bookStmt = connection.prepareStatement(insertBookSQL);
             PreparedStatement bookAuthorStmt = connection.prepareStatement(insertBookAuthorSQL)) {

            String[] headers = records.get(0);
            Map<String, Integer> headerMap = new HashMap<>();
            for (int i = 0; i < headers.length; i++) {
                headerMap.put(headers[i], i);
            }

            for (int i = 1; i < records.size(); i++) {
                String[] record = records.get(i);

                String title = record[headerMap.get("title")];
                String authorName = record[headerMap.get("author")];
                double rating = Double.parseDouble(record[headerMap.get("rating")]);
                String description = record[headerMap.get("description")];
                String language = record[headerMap.get("language")];
                String isbn = record[headerMap.get("isbn")];
                String bookFormat = record[headerMap.get("bookFormat")];
                String edition = record[headerMap.get("edition")];
                int pages = Integer.parseInt(record[headerMap.get("pages")]);
                String publisher = record[headerMap.get("publisher")];
                String publishDateStr = record[headerMap.get("publishDate")];
                String firstPublishDateStr = record[headerMap.get("firstPublishDate")];
                double likedPercent = Double.parseDouble(record[headerMap.get("likedPercent")]);
                double price = Double.parseDouble(record[headerMap.get("price")]);

                // Insert into authors
                int authorId;
                authorStmt.setString(1, authorName);
                ResultSet authorRS = authorStmt.executeQuery();
                if (authorRS.next()) {
                    authorId = authorRS.getInt("author_id");
                } else {
                    // Author already exists, retrieve ID
                    selectAuthorStmt.setString(1, authorName);
                    ResultSet selectAuthorRS = selectAuthorStmt.executeQuery();
                    if (selectAuthorRS.next()) {
                        authorId = selectAuthorRS.getInt("author_id");
                    } else {
                        throw new SQLException("Failed to retrieve author_id for " + authorName);
                    }
                    selectAuthorRS.close();
                }
                authorRS.close();

                // Insert into books
                int bookId;
                bookStmt.setString(1, title);
                bookStmt.setDouble(2, rating);
                bookStmt.setString(3, description);
                bookStmt.setString(4, language);
                bookStmt.setString(5, isbn);
                bookStmt.setString(6, bookFormat);
                bookStmt.setString(7, edition);
                bookStmt.setInt(8, pages);
                bookStmt.setString(9, publisher);

                // Handle possible null dates
                Date publishDate = null;
                Date firstPublishDate = null;
                try {
                    publishDate = Date.valueOf(publishDateStr);
                } catch (Exception e) {
                    // Date parsing failed, set to null
                }
                try {
                    firstPublishDate = Date.valueOf(firstPublishDateStr);
                } catch (Exception e) {
                    // Date parsing failed, set to null
                }
                bookStmt.setDate(10, publishDate);
                bookStmt.setDate(11, firstPublishDate);

                bookStmt.setDouble(12, likedPercent);
                bookStmt.setDouble(13, price);
                ResultSet bookRS = bookStmt.executeQuery();
                if (bookRS.next()) {
                    bookId = bookRS.getInt("book_id");
                } else {
                    throw new SQLException("Failed to insert book " + title);
                }
                bookRS.close();

                // Insert into book_authors
                bookAuthorStmt.setInt(1, bookId);
                bookAuthorStmt.setInt(2, authorId);
                bookAuthorStmt.executeUpdate();
            }
            connection.commit();
        } catch (SQLException e) {
            connection.rollback();
            throw e;
        } finally {
            connection.setAutoCommit(true);
            connection.close();
        }
    }

    @Override
    public void run(String... args) {
        LOGGER.info("--- Running DB ingestion on startup ---");
        init();
    }
}