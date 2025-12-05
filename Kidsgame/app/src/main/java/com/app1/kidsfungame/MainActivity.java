package com.app1.kidsfungame;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AdapterView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity {

    private EditText etName;
    private Spinner spYear;
    private RadioGroup rgOperator;
    private TextView tvRangeHint;
    private Button btnStart;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        etName = findViewById(R.id.etName);
        spYear = findViewById(R.id.spYear);
        rgOperator = findViewById(R.id.rgOperator);
        tvRangeHint = findViewById(R.id.tvRangeHint);
        btnStart = findViewById(R.id.btnStart);

        ArrayAdapter<Integer> yearAdapter =
                new ArrayAdapter<>(this, android.R.layout.simple_spinner_item,
                        new Integer[]{1,2,3,4,5});
        yearAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spYear.setAdapter(yearAdapter);

        rgOperator.check(R.id.rbAdd); // default

        rgOperator.setOnCheckedChangeListener((g, id) -> updateRangeHint());
        spYear.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> p, View v, int pos, long id) { updateRangeHint(); }
            public void onNothingSelected(AdapterView<?> parent) {}
        });
        updateRangeHint();

        btnStart.setOnClickListener(v -> {
            String name = etName.getText().toString().trim();
            if (TextUtils.isEmpty(name)) {
                etName.setError("Enter your name");
                return;
            }
            int year = (int) spYear.getSelectedItem();
            char op = selectedOp();

            Intent i = new Intent(MainActivity.this, GameActivity.class);
            i.putExtra("name", name);
            i.putExtra("year", year);
            i.putExtra("op", op);
            startActivity(i);
        });
    }

    private char selectedOp() {
        int id = rgOperator.getCheckedRadioButtonId();
        if (id == R.id.rbAdd) return '+';
        if (id == R.id.rbSub) return '-';
        if (id == R.id.rbMul) return 'x';
        return '+';
    }

    private void updateRangeHint() {
        int year = (int) spYear.getSelectedItem();
        char op = selectedOp();
        String range;
        if (op == 'x') {
            int max = (year==1)?5 : (year==2)?7 : (year==3)?10 : 12;
            range = "Multiplication range: 0–" + max + " tables";
        } else {
            int max = (year==1)?10 : (year==2)?20 : (year==3)?50 : (year==4)?100 : 200;
            range = "Number range: 0–" + max;
        }
        tvRangeHint.setText("Range: " + range);
    }
}
