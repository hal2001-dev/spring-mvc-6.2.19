package com.example.xiper.common.grid;

import java.lang.reflect.Method;
import java.lang.reflect.RecordComponent;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.BeanWrapperImpl;

/** 행 객체(record·getter 클래스·Map)에서 필드 값을 읽는다. */
final class RowReader {

    private static final Map<String, Method> ACCESSORS = new ConcurrentHashMap<>();

    private RowReader() {
    }

    static Object read(Object row, String field) {
        if (row == null) {
            return null;
        }
        if (row instanceof Map<?, ?> map) {
            return map.get(field);
        }
        Class<?> type = row.getClass();
        if (type.isRecord()) {
            Method accessor = ACCESSORS.computeIfAbsent(type.getName() + "#" + field, key -> {
                for (RecordComponent component : type.getRecordComponents()) {
                    if (component.getName().equals(field)) {
                        return component.getAccessor();
                    }
                }
                throw new IllegalStateException(type.getSimpleName() + " 에 필드 없음: " + field);
            });
            try {
                return accessor.invoke(row);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("필드 읽기 실패: " + field, e);
            }
        }
        return new BeanWrapperImpl(row).getPropertyValue(field);
    }
}
