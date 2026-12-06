# csv-reader

Version **2.1.0**. Read CSV rows as `List<String>` or optionally map them to Java objects.

From 1.x, update the Gradle group to `org.dustyroom`, the artifact name to `csv-reader`, and prefix library imports with `org.dustyroom.csvreader.`. Recompile consumers against the new library.

## Read rows

```java
import org.dustyroom.csvreader.reader.CsvReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

try (CsvReader reader = new CsvReader(
        Files.newInputStream(Path.of("input.csv")), StandardCharsets.UTF_8, ',', '"', '\\')) {
    while (reader.hasNext()) {
        List<String> row = reader.readRow();
        System.out.println(row);
    }
}
```

- `CsvReader(InputStream, delimiter, enclosure, escape)` accepts configurable characters;
  `enclosure` and `escape` may be `null`. Enclosed fields may span lines.
- Both readers accept an optional `Charset` immediately after the input stream.
  Without it, each byte maps directly to U+0000–U+00FF. With it, malformed or
  unmappable input throws `IOException`, including an incomplete sequence at EOF.
  Complete rows, including empty lines, can be read before a later decoding error.
  If the underlying stream throws an `IOException` during decoded reading, subsequent
  read attempts on that reader throw the same exception.
  No charset is guessed. UTF-8 and UTF-16 skip one leading BOM. For `UTF_16`,
  the BOM selects byte order (big-endian by default). For `UTF_16LE` or
  `UTF_16BE`, the selected byte order is used.
- `hasNext()` returns `false` at EOF. Repeated calls preserve the next row;
  reading from the stream may block or throw `IOException`.
- `readRow()` returns the next row, or an empty list after EOF, and may throw
  `IOException` or `CsvReadingException`.
- `close()` closes the input stream.

## Optional object mapping

Annotate the class with `@CsvRow` and each declared field with `@CsvMapping`.
Use a public class with an accessible no-argument constructor.

```csv
id,name,status,tags
1,Alice,ACTIVE,reader;editor
```

```java
import org.dustyroom.csvreader.annotation.CsvMapping;
import org.dustyroom.csvreader.annotation.CsvRow;
import java.util.List;

@CsvRow
public class Person {
    public enum Status { ACTIVE, INACTIVE }

    @CsvMapping(name = "id")
    public int id;

    @CsvMapping(name = "name")
    public String name;

    @CsvMapping(name = "status")
    public Status status;

    @CsvMapping(name = "tags", collection = true, separator = ";")
    public List<String> tags;
}
```

```java
import org.dustyroom.csvreader.reader.ObjectCsvReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

try (ObjectCsvReader<Person> reader = new ObjectCsvReader<>(
        Files.newInputStream(Path.of("people.csv")), StandardCharsets.UTF_8,
        ',', '"', '\\', true, Person.class)) {
    while (reader.hasNext()) {
        Person person = reader.readNext();
        System.out.println(person.name);
    }
}
```

- `ObjectCsvReader` adds `firstRowHeader` and the DTO class to the row-reader constructor.
  `readNext()` maps one row to a new object; call it while `hasNext()` is `true`.
- With `firstRowHeader = true`, the constructor reads the header and `name` matches
  a column exactly. Data rows must have the same number of columns as the header.
- Without a header, pass `false` and use zero-based positions, e.g.
  `@CsvMapping(ordinal = 0)`. Set either `name` or `ordinal` on each field.
- Supported values: `String`, `int`, `long`, `double`, `boolean`, their wrappers,
  and enums (case-insensitive). Values are trimmed before conversion;
  booleans follow `Boolean.parseBoolean`.
- `collection = true` maps `List<T>` or `Set<T>` with a supported element class.
  `separator` defaults to `;` and follows `String.split` regex rules.
- Mapping and conversion errors are runtime exceptions.

## Build

JDK 17:

```sh
./gradlew clean test build
```

JAR: `build/libs/csv-reader-2.1.0.jar`.

After a successful build on `master`, GitHub Actions publishes the versioned JAR under the matching `vX.Y.Z` tag. Download it from [GitHub Releases](https://github.com/Saivrem/csv-reader/releases).

## License

Licensed under the [Apache License 2.0](LICENSE).
