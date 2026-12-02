package kz.iitu.springlab.catalog;

import java.io.Serializable;

// lab 13: Serializable because the Redis cache uses the JDK serializer
public record Book(Long id, String title, String author, int year) implements Serializable {
}
