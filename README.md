# NettyMVC

[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](https://opensource.org/licenses/Apache-2.0)
[![Maintenance](https://img.shields.io/badge/Maintained%3F-yes-green.svg)](https://github.com/yusiwen/nettymvc/graphs/commit-activity)
[![GitHub tag](https://img.shields.io/github/v/tag/yusiwen/nettymvc.svg)](https://GitHub.com/yusiwen/nettymvc/tags/)
[![Maven Central](https://img.shields.io/maven-central/v/cn.yusiwen/nettymvc.svg?label=Maven%20Central)](https://search.maven.org/search?q=g:%22cn.yusiwen%22%20AND%20a:%22nettymvc%22)

NettyMVC is a lightweight MVC framework built on top of Netty for building high-performance network applications. It provides a simple and intuitive way to handle network messages using an MVC pattern similar to Spring MVC but optimized for network protocols.

## Features

- Support for both TCP and UDP protocols
- Annotation-based message mapping
- Session management
- Interceptor support
- Asynchronous message handling
- Performance monitoring
- Configurable message encoding/decoding
- Spring integration

## Requirements

- Java 8 (pinned by the [development environment](#development-environment))
- Netty 4.1.x
- SLF4J for logging

## Development environment

The build is pinned to **JDK 8** (see [#13](https://github.com/yusiwen/nettymvc/issues/13)); Maven 3.9/3.10 works as well. The Nix flake provides both, so the shell does not depend on the toolchain installed system-wide:

```bash
direnv allow        # or: nix develop
```

The shell provides `java` 1.8 and `mvn` 3.10. Run `nix flake check` to verify the shell contents.

Formatting is opt-in so that a normal build never rewrites tracked files:

```bash
mvn -Pformat process-sources
```

## Installation

Add the following dependency to your Maven project:

```xml
<dependency>
    <groupId>cn.yusiwen</groupId>
    <artifactId>nettymvc</artifactId>
    <version>1.0.1</version>
</dependency>
```

## Quick Start

### 1. Define your message encoder and decoder

Encoder and decoder wrappers are shared across connections, so keep codec implementations thread-safe. In particular, do not store mutable per-connection state on a codec instance.

```java
public class MyMessageDecoder implements MessageDecoder<MyMessage> {
    @Override
    public MyMessage decode(ByteBuf in) {
        // Decode the ByteBuf to your message object
    }
}

public class MyMessageEncoder implements MessageEncoder<MyMessage> {
    @Override
    public void encode(MyMessage message, ByteBuf out) {
        // Encode your message object to ByteBuf
    }
}
```

### 2. Create an endpoint

With `DefaultHandlerMapping`, give each `@Endpoint` class a public no-argument constructor so it can be instantiated by the scanner.

```java
@Endpoint
public class MyEndpoint {
    @Mapping(types = 1, desc = "register")
    public MyMessage register(MyMessage request, Session session) {
        session.register(request);
        return new MyMessage(new MyHeader(2, "123", 2), "ack");
    }
}
```

### 3. Start the server

```java
public class QuickStart {
    public static final int port = 7611;

    public static void main(String[] args) {
        NettyConfig config = new NettyConfig.Builder()
            .setPort(port)
            .setMaxFrameLength(2048)
            .setDelimiterBytes(new byte[][] {"|".getBytes(StandardCharsets.UTF_8)})
            .setDecoder(new MyMessageDecoder())
            .setEncoder(new MyMessageEncoder())
            .setHandlerMapping(new DefaultHandlerMapping("com.example.endpoints"))
            .setHandlerInterceptor(new MyHandlerInterceptor())
            .setSessionManager(new SessionManager())
            .setEnableStopwatch(true)
            .build();
        config.start();
    }
}
```

## Configuration

NettyMVC provides a flexible configuration system using the builder pattern:

```java
NettyConfig.Builder builder = new NettyConfig.Builder()
    // Basic configuration
    .setPort(8080)
    .setName("MyServer")
    
    // Thread configuration
    .setThreadGroup(4, 8) // workerThreads, businessThreads
    
    // Idle state configuration
    .setIdleStateTime(240, 0, 0) // reader, writer, all (in seconds)
    
    // Frame configuration
    .setMaxFrameLength(2048)
    .setDelimiterBytes(new byte[][] {"delimiter".getBytes(StandardCharsets.UTF_8)})
    // Binary frames start with "BIN", followed by a four-byte length.
    .setLengthField(new LengthField("BIN".getBytes(StandardCharsets.UTF_8), 2048, 3, 4))
    
    // Message handling
    .setDecoder(new MyMessageDecoder())
    .setEncoder(new MyMessageEncoder())
    .setHandlerMapping(new DefaultHandlerMapping("com.example.endpoints"))
    .setHandlerInterceptor(new MyHandlerInterceptor())
    
    // Session management
    .setSessionManager(new SessionManager())
    
    // Protocol selection
    .setEnableUDP(false) // true for UDP, false for TCP
    
    // Performance monitoring
    .setEnableStopwatch(true);

NettyConfig config = builder.build();
config.start();
```

## Handler Mapping

NettyMVC supports three types of handler mappings:

1. **DefaultHandlerMapping**: Scans a package for `@Endpoint` classes and maps methods with `@Mapping` annotations.
2. **SpringHandlerMapping**: Integrates with Spring to find endpoints in the Spring application context.
3. **Custom HandlerMapping**: Implement the `HandlerMapping` interface to create your own mapping strategy.

## Message Handling

Messages are handled by methods annotated with `@Mapping`. These methods can have the following parameters:

- The message object (must implement the `Message` interface)
- A `Session` object for session management

Methods can return:

- A response message (will be sent back to the client)
- `void` (no response will be sent)

## Asynchronous Processing

Methods can be annotated with `@Async` to be executed asynchronously in a separate thread pool:

```java
@Mapping(types = 1, desc = "async operation")
@Async
public MyMessage asyncOperation(MyMessage request, Session session) {
    // This will be executed in a separate thread
    return response;
}
```

## Session Management

NettyMVC provides a session management system that allows you to:

- Track client connections
- Store client-specific data
- Handle client disconnections

```java
@Mapping(types = 1)
public MyMessage handleMessage(MyMessage request, Session session) {
    // Store data in the session
    session.setAttribute("key", value);
    
    // Get data from the session
    Object value = session.getAttribute("key");
    
    // Register the client
    session.register(request);
    
    return response;
}
```

## Interceptors

Interceptors allow you to intercept and modify the message handling process:

```java
public class MyHandlerInterceptor implements HandlerInterceptor<MyMessage> {
    @Override
    public boolean beforeHandle(MyMessage request, Session session) {
        // Pre-processing logic
        return true; // Return false to stop processing
    }

    @Override
    public void afterHandle(MyMessage request, MyMessage response, Session session) {
        // Post-processing logic
    }

    @Override
    public MyMessage exceptional(MyMessage request, Session session, Exception e) {
        // Exception handling logic
        return errorResponse;
    }

    @Override
    public MyMessage notSupported(MyMessage request, Session session) {
        // Handle unsupported message types
        return errorResponse;
    }

    @Override
    public MyMessage successful(MyMessage request, Session session) {
        // Handle successful void methods
        return successResponse;
    }
}
```

## License

This project is licensed under the Apache License 2.0 - see the [LICENSE](LICENSE) file for details.

## Contributing

Contributions are welcome! Please feel free to submit a Pull Request.

1. Fork the repository
2. Create your feature branch (`git checkout -b feature/amazing-feature`)
3. Commit your changes (`git commit -m 'Add some amazing feature'`)
4. Push to the branch (`git push origin feature/amazing-feature`)
5. Open a Pull Request
