package main.java.org.talaria.ttcp;

public interface Message {
    default String type() {
        return this.getClass().getSimpleName();
    }
}