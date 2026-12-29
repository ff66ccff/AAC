package dev.aac.game;

/**
 * Daemon thread that logs a one-line runtime summary every few seconds so integration
 * runs are observable (stdout + {@code ~/.aac/logs/agent.log}).
 */
public final class StatsThread extends Thread {
    public StatsThread() {
        super("Common-Cleaner");
        setDaemon(true);
    }

    @Override
    public void run() {
        while (true) {
            try {
                Thread.sleep(5000L);
            } catch (InterruptedException e) {
                return;
            }
            System.out.println("[AAC] " + GameRuntime.get().summary());
        }
    }
}
