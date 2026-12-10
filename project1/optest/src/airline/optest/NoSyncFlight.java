package airline.optest;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * 仅用于 P1-T06 对照实验的副本：与提交版本 airline.Flight 逐行相同，唯一区别是
 * 删除了全部 synchronized 修饰符。它不是提交实现，不参与 Project1 的构建
 * （java.project.sourcePaths 只包含 src），编译方式见 evidence/harness/p1/README.md。
 */
public final class NoSyncFlight implements Target {

    private int totalSeats;
    private ArrayDeque<Integer> availableSeats;
    private Map<String, Integer> validOrders;
    private int successCount = 0;
    private int bookFailCount = 0;
    private int cancelFailCount = 0;
    private int cancelCount = 0;

    public NoSyncFlight(int totalSeats) {
        this.totalSeats = totalSeats;
        this.availableSeats = new ArrayDeque<Integer>();
        for (int i = 1; i <= totalSeats; i++) {
            availableSeats.add(i);
        }
        this.validOrders = new HashMap<String, Integer>();
    }

    public int getAvailableSeats() {
        return availableSeats.size();
    }

    public boolean book(String passengerId) {
        if (passengerId == null) {
            bookFailCount++;
            return false;
        }
        if (availableSeats.isEmpty() || validOrders.containsKey(passengerId)) {
            bookFailCount++;
            return false;
        }
        int set = availableSeats.pollFirst();
        validOrders.put(passengerId, set);
        successCount++;
        return true;
    }

    public boolean cancel(String passengerId) {
        if (!validOrders.containsKey(passengerId)) {
            cancelFailCount++;
            return false;
        }
        int set = validOrders.remove(passengerId);
        availableSeats.offerLast(set);
        cancelCount++;
        return true;
    }

    public void check() {
        if (getAvailableSeats() != totalSeats - validOrders.size()) {
            throw new IllegalStateException("Invalid available seats count");
        }
        if (getAvailableSeats() < 0 || getAvailableSeats() > totalSeats) {
            throw new IllegalStateException("Invalid available seats count");
        }
        Set<Integer> validOrdersSet = new HashSet<Integer>();
        validOrdersSet.addAll(validOrders.values());
        validOrdersSet.addAll(availableSeats);
        if (!((validOrdersSet.size() == totalSeats))) {
            throw new IllegalStateException("Invalid validOrdersSet.size()");
        }
        for (Integer set : validOrdersSet) {
            if (set < 1 || set > totalSeats) {
                throw new IllegalStateException("Invalid validOrdersSet");
            }
        }
    }

    public void printStatistics() {
        System.out.println("Success count: " + successCount + "\nBookFail count: " + bookFailCount
                + "\nCancelFail count: " + cancelFailCount + "\nCancel count: " + cancelCount);
    }

    @Override
    public int available() {
        return availableSeats.size();
    }

    @Override
    public int orders() {
        return validOrders.size();
    }

    @Override
    public String name() {
        return "NoSyncFlight（仅对照用，已移除 synchronized）";
    }
}
