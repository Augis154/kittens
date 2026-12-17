package kittens.common.net.transport;

import java.io.IOException;
import java.net.Socket;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import kittens.common.net.Message;
import kittens.common.net.Snapshot;

/**
 * The Proxy of the Proxy pattern: stands in for a {@link TcpTransport} (the real subject), which it
 * creates and owns, behind the {@link Transport} interface (the subject) that the server (the
 * client) uses. It controls access to the real {@link TcpTransport#send}, which can block: each call
 * is forwarded on the proxy's own thread, so the caller never waits. Each {@link Snapshot} holds the
 * full state, so while one is still waiting further ones are skipped; other messages are never
 * skipped, and a peer that lets too many of them pile up is disconnected.
 */
public final class TcpTransportProxy implements Transport {
  /** Far more than a working client is ever owed: the server's only such message answers a join. */
  private static final int MAX_WAITING = 64;

  private final TcpTransport realSubject;
  private final ExecutorService writer;
  private final AtomicBoolean snapshotWaiting = new AtomicBoolean();

  TcpTransportProxy(Socket socket) throws IOException {
    realSubject = new TcpTransport(socket);
    // A message is refused once the queue is full or the writer shut down; either way we are done.
    writer = new ThreadPoolExecutor(1, 1, 0, TimeUnit.SECONDS, new ArrayBlockingQueue<>(MAX_WAITING),
        TcpTransportProxy::writerThread, (refused, pool) -> close());
  }

  private static Thread writerThread(Runnable work) {
    Thread thread = new Thread(work, "transport-writer");
    thread.setDaemon(true);
    return thread;
  }

  @Override
  public void send(Message message) {
    if (message instanceof Snapshot) {
      sendSnapshot(message);
    } else {
      writer.execute(() -> realSubject.send(message));
    }
  }

  private void sendSnapshot(Message snapshot) {
    if (snapshotWaiting.compareAndSet(false, true)) {
      writer.execute(() -> {
        snapshotWaiting.set(false);
        realSubject.send(snapshot);
      });
    }
  }

  @Override
  public void readLoop(Consumer<Message> onMessage) {
    try {
      realSubject.readLoop(onMessage);
    } finally {
      close();
    }
  }

  /** Whatever has not reached the real subject yet is dropped. */
  @Override
  public void close() {
    writer.shutdownNow();
    realSubject.close();
  }
}
