package airline.optest;

/**
 * 选做测试 P1-T04～T06 使用的被测目标抽象。
 * 使同一套并发驱动可以同时压到提交版本的 Flight 与仅用于对照实验的无同步副本。
 */
public interface Target {
    boolean book(String id);

    boolean cancel(String id);

    /** 不变量校验，违反时抛 IllegalStateException（与 Flight.check() 语义相同）。 */
    void check();

    int available();

    int orders();

    String name();
}
