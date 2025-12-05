package com.app1.kidsfungame;

public class Question {
    public final int a;
    public final int b;
    public final char op; // '+', '-', 'x'
    public final int correct;

    public Question(int a, int b, char op) {
        this.a = a; this.b = b; this.op = op;
        switch (op) {
            case '+': this.correct = a + b; break;
            case '-': this.correct = a - b; break;
            case 'x': this.correct = a * b; break;
            default: throw new IllegalArgumentException("Invalid operator");
        }
    }

    public String text() { return a + " " + op + " " + b + " = ?"; }
}
