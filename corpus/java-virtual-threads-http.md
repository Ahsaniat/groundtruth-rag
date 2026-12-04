# Java 21 Virtual Threads and HTTP

Virtual threads are lightweight threads managed by the Java virtual machine rather than the
operating system. They make blocking code scale: a server can keep many requests in flight without
a large platform-thread pool. Java 21 includes virtual threads as a final feature.

## How they work

A virtual thread runs on a small number of carrier threads. When it blocks on I/O, the JVM unmounts
it from the carrier and schedules another virtual thread, so the carrier is not wasted. The
programming model stays the same as an ordinary thread: code can block, use try-with-resources and
throw exceptions. The benefit is throughput for I/O-bound work such as calling an embedding service
or a database.

## Pitfalls

Virtual threads should not be pooled. Pooling exists to limit scarce platform threads; virtual
threads are cheap, and a pool defeats their purpose by capping concurrency. A virtual thread can be
pinned to its carrier by a synchronized block or by a native call, which prevents unmounting and
can reduce throughput. Prefer java.util.concurrent locks, which do not pin, in code that runs on
virtual threads.

## HTTP clients

The java.net.http.HttpClient supports an executor. Supplying a virtual-thread executor lets
concurrent requests run on virtual threads. Timeouts should be set explicitly on the client and on
each request, because a remote embedding or language-model service can hang. Response bodies
should be bounded and errors should be turned into clear domain messages rather than leaking a
stack trace to the caller.

## When to use them

Virtual threads are a good fit for services that spend most of their time waiting: API gateways,
RAG pipelines, and orchestration code that calls several services. They do not make CPU-bound work
faster, because the number of cores still limits computation. Measure throughput and latency before
and after switching, and keep platform threads for work that must be isolated.
