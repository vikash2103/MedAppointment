package com.app1.kidsfungame;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import java.util.Locale;

public class ResultActivity extends AppCompatActivity {

    private TextView tvSummary, tvHighScore;
    private Button btnPlayAgain, btnExit;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_result);

        tvSummary = findViewById(R.id.tvSummary);
        tvHighScore = findViewById(R.id.tvHighScore);
        btnPlayAgain = findViewById(R.id.btnPlayAgain);
        btnExit = findViewById(R.id.btnExit);

        String name = getIntent().getStringExtra("name");
        int year = getIntent().getIntExtra("year", 1);
        char op = getIntent().getCharExtra("op", '+');
        int score = getIntent().getIntExtra("score", 0);
        int total = getIntent().getIntExtra("total", 5);

        String opWord = op=='+'? "Addition" : op=='-'? "Subtraction" : "Multiplication";
        String msg = String.format(Locale.US, "Well done, %s!\nYou practiced %s (Year %d)\nScore: %d/%d",
                name, opWord, year, score, total);
        tvSummary.setText(msg);

        // High score across runs
        SharedPreferences sp = getSharedPreferences("game_prefs", Context.MODE_PRIVATE);
        int high = sp.getInt("highscore", 0);
        if (score > high) {
            high = score;
            sp.edit().putInt("highscore", high).apply();
        }
        tvHighScore.setText("High Score: " + high);

        btnPlayAgain.setOnClickListener(v -> {
            Intent i = new Intent(ResultActivity.this, MainActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(i);
            finish();
        });

        btnExit.setOnClickListener(v -> finishAffinity());
    }
}
