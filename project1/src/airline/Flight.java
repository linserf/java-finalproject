package airline;

import java.util.Map;
import java.util.HashMap;
import java.util.ArrayDeque;
import java.util.Set;
import java.util.HashSet;

public class Flight {
    private int totalSeats;
    private ArrayDeque<Integer> availableSeats;
    private Map<String, Integer> validOrders;
    private int successCount = 0;
    private int bookFailCount = 0;
    private int cancelFailCount = 0;
    private int cancelCount = 0;
    
    public Flight(int totalSeats) {
        this.totalSeats = totalSeats;
        this.availableSeats = new ArrayDeque<Integer>();
        for(int i = 1; i <= totalSeats; i++){
            availableSeats.add(i);
        }
        this.validOrders = new HashMap<String, Integer>();
    }

    synchronized public int getAvailableSeats(){
        return availableSeats.size();
    }
    public synchronized String print(){
        return "Total seats: " + totalSeats + "\nAvailable seats: " + getAvailableSeats() + "\nValid orders: " + validOrders.size();

    }

    public synchronized boolean book(String passengerId){
        if(passengerId == null){
            bookFailCount++;
            return false;
        }
        if(availableSeats.isEmpty() || validOrders.containsKey(passengerId)){
            bookFailCount++;
            return false;
        }
        int set = availableSeats.pollFirst();
        validOrders.put(passengerId, set);
        successCount++;
        return true;
    }
    public synchronized boolean cancel(String passengerId){
        if(!validOrders.containsKey(passengerId)){
            cancelFailCount++;
            return false;
        }
        int set = validOrders.remove(passengerId);
        availableSeats.offerLast(set);
        cancelCount++;
        return true;
    }
    public synchronized void check(){
        if(getAvailableSeats() != totalSeats - validOrders.size()){
            throw new IllegalStateException("Invalid available seats count");
        }
        if(getAvailableSeats() < 0 || getAvailableSeats() > totalSeats){
            throw new IllegalStateException("Invalid available seats count");
        }
        Set<Integer> validOrdersSet = new HashSet<Integer>();
        validOrdersSet.addAll(validOrders.values());
        validOrdersSet.addAll(availableSeats);
        if(!((validOrdersSet.size() == totalSeats))){
            throw new IllegalStateException("Invalid validOrdersSet.size()");
        }
        for(Integer set : validOrdersSet){
            if(set < 1 || set > totalSeats){
                throw new IllegalStateException("Invalid validOrdersSet");
            }
        }
    }
    public synchronized void printStatistics(){
        System.out.println("Success count: " + successCount + "\nBookFail count: " + bookFailCount + "\nCancelFail count: " + cancelFailCount + "\nCancel count: " + cancelCount);
    }
}

