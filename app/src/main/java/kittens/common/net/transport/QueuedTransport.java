package kittens.common.net.transport;

import java.util.ArrayDeque;
import java.util.Queue;
import java.util.function.Consumer;
import kittens.common.net.Message;
import kittens.common.net.Snapshot;

/**
 * A {@link Transport} whose {@link #send} never blocks: the Proxy of the Proxy pattern, standing in
 * for a real subject such as {@link TcpTransport}. It controls access to the real {@code send}: its
 * own thread decides when that happens, and whether it happens at all. Each {@link Snapshot} holds
 * the full state, so a peer that falls behind is only owed the newest; other messages always wait
 * their turn, and a peer that lets too many of them pile up is disconnected.
 */
public final class QueuedTransport implements Transport {
  /** Far more than a working client is ever owed: the server's only such message answers a join. */
  private static final int MAX_WAITING = 64;

  private final Transport real;
  /** Everything but snapshots, oldest first. Guarded by this, as are the two fields below. */
  private final Queue<Message> waiting = new ArrayDeque<>();
  private Snapshot newest;
  private boolean closed;

  public QueuedTransport(Transport real) {
    this.real = real;
    Thread writer = new Thread(this::writeLoop, "transport-writer");
    writer.setDaemon(true);
    writer.start();
  }

  @Override
  public synchronized void send(Message message) {
    if (closed) {
      return;
    }
    if (message instanceof Snapshot snapshot) {
      newest = snapshot;
    } else if (waiting.size() < MAX_WAITING) {
      waiting.add(message);
    } else {
      close();
    }
    notifyAll();
  }

  @Override
  public void readLoop(Consumer<Message> onMessage) {
    try {
      real.readLoop(onMessage);
    } finally {
      close();
    }
  }

  /** Whatever has not reached the real transport yet is dropped. */
  @Override
  public void close() {
    synchronized (this) {
      closed = true;
      notifyAll();
    }
    real.close();
  }

  private void writeLoop() {
    try {
      for (Message next; (next = awaitNext()) != null; ) {
        real.send(next);
      }
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    } finally {
      close();
    }
  }

  /** The next message owed to the peer, or {@code null} once closed. */
  private synchronized Message awaitNext() throws InterruptedException {
    while (!closed && waiting.isEmpty() && newest == null) {
      wait();
    }
    if (closed) {
      return null;
    }
    if (!waiting.isEmpty()) {
      return waiting.remove();
    }
    Message next = newest;
    newest = null;
    return next;
  }
}
