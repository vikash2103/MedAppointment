package com.app1.kidsfungame;

import android.content.Intent;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.text.TextUtils;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;
import java.util.Locale;
import java.util.Random;

public class GameActivity extends AppCompatActivity {

    private TextView tvHeader, tvProgress, tvTimer, tvQuestion, tvFeedback;
    private EditText etAnswer;
    private Button btnSubmit;
    private Button btnNum0, btnNum1, btnNum2, btnNum3, btnNum4, btnNum5, btnNum6, btnNum7, btnNum8, btnNum9, btnMinus, btnClear;

    private String name;
    private int year;
    private char op;
    private final int TOTAL_Q = 5;

    private final ArrayList<Question> questions = new ArrayList<>();
    private int idx = 0;
    private int score = 0;

    private CountDownTimer timer;
    private static final long PER_Q_MS = 20_000; // 20s per question

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_game);

        tvHeader = findViewById(R.id.tvHeader);
        tvProgress = findViewById(R.id.tvProgress);
        tvTimer = findViewById(R.id.tvTimer);
        tvQuestion = findViewById(R.id.tvQuestion);
        tvFeedback = findViewById(R.id.tvFeedback);
        etAnswer = findViewById(R.id.etAnswer);
        btnSubmit = findViewById(R.id.btnSubmit);

        btnNum0 = findViewById(R.id.btnNum0);
        btnNum1 = findViewById(R.id.btnNum1);
        btnNum2 = findViewById(R.id.btnNum2);
        btnNum3 = findViewById(R.id.btnNum3);
        btnNum4 = findViewById(R.id.btnNum4);
        btnNum5 = findViewById(R.id.btnNum5);
        btnNum6 = findViewById(R.id.btnNum6);
        btnNum7 = findViewById(R.id.btnNum7);
        btnNum8 = findViewById(R.id.btnNum8);
        btnNum9 = findViewById(R.id.btnNum9);
        btnMinus = findViewById(R.id.btnMinus);
        btnClear = findViewById(R.id.btnClear);

        name = getIntent().getStringExtra("name");
        year = getIntent().getIntExtra("year", 1);
        op = getIntent().getCharExtra("op", '+');

        tvHeader.setText(String.format(Locale.US, "%s practicing %s", name,
                op=='+'? "Addition" : op=='-'? "Subtraction" : "Multiplication"));

        buildQuestions();
        showCurrent();

        btnSubmit.setOnClickListener(v -> checkAndNext());
        setupKeypad();
    }

    private void setupKeypad() {
        View.OnClickListener addTxt = vv -> {
            Button b = (Button) vv;
            etAnswer.append(b.getText());
        };
        btnNum0.setOnClickListener(addTxt);
        btnNum1.setOnClickListener(addTxt);
        btnNum2.setOnClickListener(addTxt);
        btnNum3.setOnClickListener(addTxt);
        btnNum4.setOnClickListener(addTxt);
        btnNum5.setOnClickListener(addTxt);
        btnNum6.setOnClickListener(addTxt);
        btnNum7.setOnClickListener(addTxt);
        btnNum8.setOnClickListener(addTxt);
        btnNum9.setOnClickListener(addTxt);
        btnMinus.setOnClickListener(v -> etAnswer.append("-"));
        btnClear.setOnClickListener(v -> etAnswer.setText(""));
    }

    private void buildQuestions() {
        Random r = new Random();
        for (int i=0; i<TOTAL_Q; i++) {
            int a,b;
            if (op == 'x') {
                int max = (year==1)?5 : (year==2)?7 : (year==3)?10 : 12;
                a = r.nextInt(max+1);
                b = r.nextInt(max+1);
                if (a==0 && b==0) b = 1;
            } else {
                int max = (year==1)?10 : (year==2)?20 : (year==3)?50 : (year==4)?100 : 200;
                a = r.nextInt(max+1);
                b = r.nextInt(max+1);
                if (op=='-' && r.nextBoolean()) {
                    if (a < b) { int t = a; a = b; b = t; }
                }
            }
            questions.add(new Question(a,b,op));
        }
    }

    private void showCurrent() {
        if (idx >= TOTAL_Q) {
            finishGame();
            return;
        }
        Question q = questions.get(idx);
        tvProgress.setText(String.format(Locale.US, "Question %d/%d   Score: %d", (idx+1), TOTAL_Q, score));
        tvQuestion.setText(q.text());
        tvFeedback.setText("");
        etAnswer.setText("");
        startTimer();
    }

    private void startTimer() {
        cancelTimer();
        timer = new CountDownTimer(PER_Q_MS, 1000) {
            public void onTick(long ms) {
                tvTimer.setText(String.format(Locale.US, "Time: %ds", ms/1000));
            }
            public void onFinish() {
                tvTimer.setText("Time: 0s");
                tvFeedback.setText("⏰ Time up! Answer was: " + questions.get(idx).correct);
                tvFeedback.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_PRESS);
                idx++;
                tvQuestion.postDelayed(GameActivity.this::showCurrent, 700);
            }
        }.start();
    }

    private void cancelTimer() {
        if (timer != null) {
            timer.cancel();
            timer = null;
        }
    }

    private void checkAndNext() {
        cancelTimer();
        String ans = etAnswer.getText().toString().trim();
        if (TextUtils.isEmpty(ans)) {
            etAnswer.setError("Enter an answer");
            startTimer();
            return;
        }
        int userAns;
        try {
            userAns = Integer.parseInt(ans);
        } catch (NumberFormatException e) {
            etAnswer.setError("Invalid number");
            startTimer();
            return;
        }
        Question q = questions.get(idx);
        if (userAns == q.correct) {
            score++;
            tvFeedback.setText("✅ Correct!");
        } else {
            tvFeedback.setText("❌ Wrong. Correct: " + q.correct);
            tvFeedback.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
        }
        idx++;
        tvQuestion.postDelayed(this::showCurrent, 600);
    }

    private void finishGame() {
        Intent i = new Intent(GameActivity.this, ResultActivity.class);
        i.putExtra("name", name);
        i.putExtra("year", year);
        i.putExtra("op", op);
        i.putExtra("score", score);
        i.putExtra("total", TOTAL_Q);
        startActivity(i);
        finish();
    }

    @Override
    protected void onDestroy() {
        cancelTimer();
        super.onDestroy();
    }
}
