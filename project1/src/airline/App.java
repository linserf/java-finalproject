package airline;

public class App {
    public static void main(String[] args) throws Exception {
       
       int PassengerNotCancel = 20;
       int PassengerCancel = 5;
       int TotalSeats = 20;

       int TotalPassenger = PassengerNotCancel + PassengerCancel;
       Flight flight = new Flight(TotalSeats);
       Thread[] passengers = new Thread[TotalPassenger];
       for (int i = 0; i < PassengerCancel; i++) {
            passengers[i] = new Thread(new Passenger(flight, String.valueOf(i), true));
            passengers[i].start();
        }
        for (int i = PassengerCancel; i < TotalPassenger; i++) {
            passengers[i] = new Thread(new Passenger(flight, String.valueOf(i), false));
            Thread.sleep(10);
            passengers[i].start();
        }
        for (Thread passenger : passengers) {
            passenger.join();
            flight.check();
        }
        flight.printStatistics();
        System.out.println(flight.print());



    }
}

