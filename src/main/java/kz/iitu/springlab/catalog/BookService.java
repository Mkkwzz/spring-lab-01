package kz.iitu.springlab.catalog;

import org.springframework.cache.annotation.CacheConfig;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

// lab 13: cache "books" lives in Redis (simple map in tests)
@Service
@CacheConfig(cacheNames = "books")
public class BookService {

    private final BookRepository repository;

    public BookService(BookRepository repository) {
        this.repository = repository;
    }

    // author == null -> все книги, иначе фильтр по фрагменту имени автора без учёта регистра
    public List<Book> findAll(String author) {
        if (author == null || author.isBlank()) {
            return repository.findAll();
        }
        String needle = author.toLowerCase(Locale.ROOT);
        return repository.findAll().stream()
                .filter(b -> b.author().toLowerCase(Locale.ROOT).contains(needle))
                .toList();
    }

    // Вариант 2: книги заданного года издания
    public List<Book> findByYear(int year) {
        return repository.findAll().stream()
                .filter(b -> b.year() == year)
                .toList();
    }

    // lab 13: null is not cached, so a missing book is looked up again next time
    @Cacheable(key = "#id", unless = "#result == null")
    public Book byId(long id) {
        return repository.findById(id).orElse(null);
    }

    public Book create(Book book) {
        // id из тела запроса игнорируется: новый идентификатор выдаёт репозиторий
        return repository.save(new Book(null, book.title(), book.author(), book.year()));
    }

    @CacheEvict(key = "#id")
    public Optional<Book> replace(long id, Book book) {
        if (!repository.existsById(id)) {
            return Optional.empty();
        }
        return Optional.of(repository.save(new Book(id, book.title(), book.author(), book.year())));
    }

    // lab 10: only an administrator may delete, whichever controller calls this method
    @PreAuthorize("hasRole('ADMIN')")
    @CacheEvict(key = "#id")
    public boolean delete(long id) {
        return repository.deleteById(id);
    }
}
