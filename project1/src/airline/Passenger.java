package airline;

public class Passenger implements Runnable {
    private Flight flight;
    private String passengerId;
    private boolean willCancel;
    
    public Passenger(Flight flight, String passengerId, boolean willCancel){
        this.flight = flight;
        this.passengerId = passengerId;
        this.willCancel = willCancel;
    }
    @Override
    public void run()  {
        boolean status = flight.book(passengerId);
        flight.check();
        System.out.println("Passenger " + passengerId + " booked: " + status + " " + Thread.currentThread().getName());
        if(willCancel){
            Thread.yield();
            status = flight.cancel(passengerId);
            System.out.println("Passenger " + passengerId + " canceled: " + status + " " + Thread.currentThread().getName());
        }
    }
}
