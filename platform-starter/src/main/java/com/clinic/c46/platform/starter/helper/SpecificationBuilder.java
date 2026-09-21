package com.clinic.c46.platform.starter.helper;

import org.springframework.data.jpa.domain.Specification;

import java.util.List;

public interface SpecificationBuilder {

    <T> Specification<T> fieldLike(String field, String value);

    <T> Specification<T> fieldEquals(String field, Object value);

    <T> Specification<T> keyword(String keyword, List<String> fields);

    <T, V> Specification<T> in(String field, List<V> values);

    <T, F extends Comparable<? super F>> Specification<T> fromTo(String field, Class<F> fieldType, F from, F to);

    <T> Specification<T> notDeleted();
}
