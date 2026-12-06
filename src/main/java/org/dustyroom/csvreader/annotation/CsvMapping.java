package org.dustyroom.csvreader.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface CsvMapping {

    String name() default "";

    int ordinal() default -1;

    boolean collection() default false;

    String separator() default ";";
}
