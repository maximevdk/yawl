# Yet Another Web Library (framework?)
**Disclaimer**: This is a personal hobby project and is not intended for production use.  
I am developing my own web framework entirely from scratch, without any external assistance.  
With 11+ years of experience using Spring and Spring Boot, I have undoubtedly drawn some inspiration from them.  
However, while certain aspects may appear similar, all code has been written independently by me.

## Installation (maven)
```xml
<dependency>
    <groupId>io.github.maximevdk</groupId>
    <artifactId>yawl</artifactId>
    <version>0.0.6</version>
</dependency>
```

### Building an executable jar
```xml
<plugin>
    <groupId>io.github.maximevdk</groupId>
    <artifactId>yawl-maven-plugin</artifactId>
    <version>0.0.3</version>
    <executions>
        <execution>
            <goals>
                <goal>compile</goal>
                <goal>package</goal>
            </goals>
        </execution>
    </executions>
</plugin>
```

optionally you can provide a main class in case you have more than one on the classpath.

```xml

<configuration>
    <mainClass>com.example.MainClass</mainClass>
</configuration>
```

## Usage

### Creating a new runnable application
```java
public class Application {
    public static void main(String[] args) {
        YawlApplication.run(Application.class, args);
    }
}
```

### Creating a controller

```java
import com.yawl.annotations.GetMapping;
import com.yawl.annotations.WebController;

@WebController(path = "ping")
public class PingController {

    @GetMapping
    public String ping() {
        return "pong";
    }  
    
    @GetMapping("/{id}")
    public String pingById(@PathParam(name = "id") String id) {
        return "pong";
    }
}
```

### Creating a bean


#### Using @Service annotation
```java
import com.yawl.annotations.GetMapping;
import com.yawl.annotations.Service;

@Service
public class PingService {
    public String ping() {
        return "pong";
    }
}
```

#### Using a configuration class
``` java
@Configuration
public class ApplicationConfiguration {
    @Bean(name = "pongDatabase")
    public InMemoryDatabase<String, Pong> pongDatabase() {
        return new InMemoryDatabase<>() {};
    }
}
```

### Loading beans only when a class is on the classpath
Use `@ConditionalOnClass` on a component, a configuration class or a `@Bean` method to support optional dependencies.

```java
@Configuration
@ConditionalOnClass(PrometheusMeterRegistry.class)
public class PrometheusConfiguration {
    // only loaded when the application adds the Prometheus registry
}
```

Use `@ConditionalOnClassName` with the fully qualified name when the class is not available at compile time:

```java
@ConditionalOnClassName("io.micrometer.prometheusmetrics.PrometheusMeterRegistry")
```

- When several conditions are combined, including `@Conditional`, all of them must pass.
- If a `@Bean` method has an optional type in its signature, put it in its own configuration class and add the
  condition to that class. A condition on the method is not enough, because reading the methods of a class
  fails when any signature uses a missing class.
