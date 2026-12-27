---
id: jspecify-null-safety
title: 'Use JSpecify nullness annotations instead of org.springframework.lang'
category: spring-boot
kind: deprecated
applies: boot>=4.0
note: 'Spring Framework 7 (Spring Boot 4) deprecates @Nullable, @NonNull, @NonNullApi and @NonNullFields in org.springframework.lang. Use JSpecify (org.jspecify.annotations), which spring-core 7 depends on.'
source: https://docs.spring.io/spring-framework/reference/core/null-safety.html
modern-since: 2024
limit: 1
detect:
  - 'code *.java /^\s*import\s+org\.springframework\.lang\.(?:Nullable|NonNull|NonNullApi|NonNullFields)\s*;/'
  - 'code *.java /@org\.springframework\.lang\.(?:Nullable|NonNull|NonNullApi|NonNullFields)\b/'
---

Spring's own nullness annotations follow JSR 305 and are deprecated as of Spring Framework 7. JSpecify replaces them, and Spring Framework itself is now annotated with JSpecify. The switch is more than an import change: JSpecify annotations apply to the type, so arrays and varargs need the annotation in a different place to keep their meaning.

## Before

```java
import org.springframework.lang.NonNull;
import org.springframework.lang.Nullable;

@Service
public class CustomerService {

    @Nullable
    private String defaultRegion;

    @Nullable
    public Customer findByEmail(@NonNull String email) {
        return repository.findByEmail(email);
    }

    public String regions(@Nullable String... regions) {
        return regions == null ? "" : String.join(",", regions);
    }
}
```

```java file=package-info.java
@org.springframework.lang.NonNullApi
@org.springframework.lang.NonNullFields
package com.example.customers;
```

## After

```java
import org.jspecify.annotations.Nullable;

@Service
public class CustomerService {

    private @Nullable String defaultRegion;

    public @Nullable Customer findByEmail(String email) {
        return repository.findByEmail(email);
    }

    public String regions(String @Nullable ... regions) {
        return regions == null ? "" : String.join(",", regions);
    }
}
```

```java file=package-info.java
@NullMarked
package com.example.customers;

import org.jspecify.annotations.NullMarked;
```

## Notes

| `org.springframework.lang` | JSpecify (`org.jspecify.annotations`) |
|---|---|
| `@NonNullApi`, `@NonNullFields` on a package | `@NullMarked` on the package (also allowed on a module, class, method or constructor) |
| `@Nullable` | `@Nullable`, placed on the type |
| `@NonNull` | Usually nothing: in `@NullMarked` code an unannotated type is non-null. `@NonNull` exists for the rare case that needs it |

- Arrays and varargs change meaning. With Spring's annotation, `@Nullable Object[] array` meant the array may be null. With JSpecify it means the elements may be null; write `Object @Nullable [] array` for a nullable array, and `String @Nullable ... regions` for nullable varargs. `@Nullable Object @Nullable []` allows both.
- Put the annotation next to the type: `private @Nullable String field` and `public @Nullable String method()`. On a nested or fully qualified type it goes after the last dot, as in `Cache.@Nullable ValueWrapper`. javac rejects `@Nullable java.util.Map.Entry<K, V>` with "scoping construct cannot be annotated with type-use annotation".
- In `@NullMarked` code there is no need for `@NonNull` to undo a `@Nullable` from a super method. Leave the override unannotated.
- On Spring Boot 4 no new dependency is needed: `spring-core` 7.0 declares `org.jspecify:jspecify` 1.0.0 as a compile dependency ([spring-core 7.0.0 POM](https://repo1.maven.org/maven2/org/springframework/spring-core/7.0.0/spring-core-7.0.0.pom)).
- The annotations document intent; they do not check anything at build time. The Spring team shows how to enforce them with NullAway in [Null Safety in Spring applications with JSpecify and NullAway](https://spring.io/blog/2025/03/10/null-safety-in-spring-apps-with-jspecify-and-null-away/).
- Kotlin reads JSpecify and JSR 305 annotations differently, so Kotlin code that calls Spring APIs may see changed nullability after the upgrade ([Spring Framework 7.0 release notes](https://github.com/spring-projects/spring-framework/wiki/Spring-Framework-7.0-Release-Notes)).
- `org.springframework.lang` also holds annotations that are not deprecated, such as `@Contract`. Only the four nullness annotations are flagged, and a wildcard import of the package is left alone.
