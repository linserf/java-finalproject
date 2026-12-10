package airline.optest;

import airline.Flight;

/**
 * 把提交版本的 airline.Flight 适配为 Target。
 * 这里不加任何包装锁、不改任何行为，P1-T04/T05 直接调用被提交的实现。
 */
public final class SyncTarget implements Target {

    private final Flight flight;

    public SyncTarget(int totalSeats) {
        this.flight = new Flight(totalSeats);
    }

    @Override
    public boolean book(String id) {
        return flight.book(id);
    }

    @Override
    public boolean cancel(String id) {
        return flight.cancel(id);
    }

    @Override
    public void check() {
        flight.check();
    }

    @Override
    public int available() {
        return flight.getAvailableSeats();
    }

    @Override
    public int orders() {
        // Flight 未暴露有效订单数，从 print() 的文本中取，避免为了测试而改动提交版源码。
        for (String line : flight.print().split("\n")) {
            if (line.startsWith("Valid orders:")) {
                return Integer.parseInt(line.substring("Valid orders:".length()).trim());
            }
        }
        throw new IllegalStateException("print() 输出中没有 Valid orders 行");
    }

    @Override
    public String name() {
        return "Flight（提交版本，全部方法 synchronized）";
    }

    /** 直接转发到提交版本的统计输出，供 P1-T04 记录累计计数。 */
    public void printStatistics() {
        flight.printStatistics();
    }
}
