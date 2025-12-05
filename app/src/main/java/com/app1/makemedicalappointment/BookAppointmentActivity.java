package com.app1.makemedicalappointment;

import android.content.Intent;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.style.ForegroundColorSpan;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import android.view.LayoutInflater;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AlertDialog;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import com.app1.makemedicalappointment.databinding.ActivityBookAppointmentBinding;
import com.app1.makemedicalappointment.model.AppointmentModel;
import com.app1.makemedicalappointment.util.DoctorNameFormatter;
import com.app1.makemedicalappointment.adapter.TimeSlotAdapter;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import androidx.core.content.ContextCompat;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import androidx.recyclerview.widget.LinearLayoutManager;

public class BookAppointmentActivity extends AppCompatActivity {

    public static final String EXTRA_DOCTOR_ID = "EXTRA_DOCTOR_ID";
    public static final String EXTRA_DOCTOR_NAME = "EXTRA_DOCTOR_NAME";
    public static final String EXTRA_DOCTOR_SPECIALIZATION = "EXTRA_DOCTOR_SPECIALIZATION";
    public static final String EXTRA_DOCTOR_ADDRESS = "EXTRA_DOCTOR_ADDRESS";
    public static final String EXTRA_REASON = "EXTRA_REASON";
    public static final String EXTRA_AVAILABILITY_MILLIS = "EXTRA_AVAILABILITY_MILLIS";
    public static final String EXTRA_DAY_LABEL = "EXTRA_DAY_LABEL";

    private static final String TAG = "BookAppointment";
    private static final int REQUEST_SELECT_PHARMACY = 1001;
    
    private ActivityBookAppointmentBinding binding;
    private FirebaseAuth auth;
    private FirebaseFirestore db;

    private String doctorId;
    private String doctorName;
    private String doctorSpecialization;
    private String doctorAddress;
    
    private Long selectedAvailabilityMillis = null;
    private String selectedDayLabel = null;
    private Calendar availabilityCalendar = Calendar.getInstance();
    private Calendar slotsDayCalendar = Calendar.getInstance();
    private String patientName;
    
    // Pharmacy selection result
    private String selectedPharmacyId = null;
    private String selectedPharmacyName = null;
    private String selectedPharmacyAddress = null;

    // Doctor availability from Firestore
    private List<String> availabilityDays;
    private Map<String, String> availabilitySchedule;

    // Time slots UI
    private TimeSlotAdapter timeSlotAdapter;

    /**
     * Styles a TextView so that only the word "Available" is green.
     */
    private void styleAvailableWord(@Nullable android.widget.TextView textView) {
        if (textView == null) return;
        CharSequence cs = textView.getText();
        if (cs == null) return;
        String fullText = cs.toString();
        int start = fullText.indexOf("Available");
        if (start < 0) return;
        SpannableString span = new SpannableString(fullText);
        int end = start + "Available".length();
        int green = ContextCompat.getColor(this, R.color.ml_green_600);
        span.setSpan(new ForegroundColorSpan(green), start, end, SpannableString.SPAN_EXCLUSIVE_EXCLUSIVE);
        textView.setText(span);
    }
    
    // Activity result launcher for pharmacy selection
    private final ActivityResultLauncher<Intent> pharmacySelectionLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    selectedPharmacyId = result.getData().getStringExtra(SelectPharmacyActivity.EXTRA_PHARMACY_ID);
                    selectedPharmacyName = result.getData().getStringExtra(SelectPharmacyActivity.EXTRA_PHARMACY_NAME);
                    selectedPharmacyAddress = result.getData().getStringExtra(SelectPharmacyActivity.EXTRA_PHARMACY_ADDRESS);
                    // Now submit the appointment with selected pharmacy
                    submitAppointmentWithPharmacy();
                }
            });

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityBookAppointmentBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        doctorId = getIntent().getStringExtra(SelectDoctorActivity.EXTRA_DOCTOR_ID);
        doctorName = getIntent().getStringExtra(SelectDoctorActivity.EXTRA_DOCTOR_NAME);
        doctorSpecialization = getIntent().getStringExtra(SelectDoctorActivity.EXTRA_DOCTOR_SPECIALIZATION);
        doctorAddress = getIntent().getStringExtra(SelectDoctorActivity.EXTRA_DOCTOR_ADDRESS);

        if (TextUtils.isEmpty(doctorId)) {
            Toast.makeText(this, "Doctor info missing", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        // Load patient name (for summary text)
        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser != null) {
            db.collection("users").document(currentUser.getUid())
                    .get()
                    .addOnSuccessListener(snapshot -> {
                        if (snapshot != null && snapshot.exists()) {
                            String name = snapshot.getString("name");
                            if (name != null && !name.isEmpty()) {
                                patientName = name;
                            } else {
                                patientName = currentUser.getEmail();
                            }
                        } else {
                            patientName = currentUser.getEmail();
                        }
                    })
                    .addOnFailureListener(e -> {
                        patientName = currentUser.getEmail();
                    });
        }
        
        // Check if doctor is on leave
        checkDoctorAvailability();

        // Format doctor name with verified badge
        // Ensure doctor name has proper format
        String formattedDoctorName = doctorName;
        if (formattedDoctorName != null && !formattedDoctorName.startsWith("Dr.") && !formattedDoctorName.startsWith("Dr ")) {
            // Remove Mr./Mrs. prefix if present
            if (formattedDoctorName.startsWith("Mr. ")) {
                formattedDoctorName = formattedDoctorName.substring(4);
            } else if (formattedDoctorName.startsWith("Mrs. ")) {
                formattedDoctorName = formattedDoctorName.substring(5);
            }
            formattedDoctorName = "Dr. " + formattedDoctorName;
        }
        
        // Add specialist if available and not already in name
        if (doctorSpecialization != null && !doctorSpecialization.isEmpty() && !formattedDoctorName.contains("(")) {
            formattedDoctorName = formattedDoctorName + " (" + doctorSpecialization + ")";
        }
        
        SpannableString formattedName = DoctorNameFormatter.formatDoctorNameWithBadge(this, formattedDoctorName);
        binding.tvDoctorName.setText(formattedName);
        // TextView should render ImageSpan automatically
        binding.tvDoctorSpecialization.setText(doctorSpecialization);

        // Style instruction texts so only the word "Available" is green
        styleAvailableWord(binding.tvSlotsInstruction);
        styleAvailableWord(binding.tvReasonInstruction);

        // Setup time slots list
        timeSlotAdapter = new TimeSlotAdapter();
        binding.rvTimeSlots.setLayoutManager(new LinearLayoutManager(this));
        binding.rvTimeSlots.setAdapter(timeSlotAdapter);
        timeSlotAdapter.setOnSlotClickListener(slot -> {
            if (slot.booked) {
                // Show who booked this time (if known)
                String name = slot.bookedByName != null ? slot.bookedByName : "another patient";
                new AlertDialog.Builder(this)
                        .setTitle("Time already booked")
                        .setMessage("This time slot is already booked by " + name + ". Please select another slot.")
                        .setPositiveButton("OK", null)
                        .show();
            } else {
                // Use this slot as patient's availability preference
                selectedAvailabilityMillis = slot.startMillis;
                selectedDayLabel = new SimpleDateFormat("EEEE, dd MMM yyyy", Locale.getDefault())
                        .format(slotsDayCalendar.getTime());
                String timeLabel = slot.label;

                // Mark this slot as currently being processed so others are shown as Processing...
                if (timeSlotAdapter != null) {
                    timeSlotAdapter.setProcessingStartMillis(slot.startMillis);
                }

                // Ensure switch is ON and show selection
                binding.switchSendAvailability.setChecked(true);
                binding.layoutAvailability.setVisibility(View.VISIBLE);
                binding.tvSelectedDayTime.setText("Selected: " + selectedDayLabel + " at " + timeLabel);

                Toast.makeText(this, "Selected slot " + timeLabel + " for this appointment request.", Toast.LENGTH_SHORT).show();

                // Make sure the reason card and submit button are visible
                if (binding.cardReasonForVisit != null) {
                    binding.cardReasonForVisit.setVisibility(View.VISIBLE);
                }
                binding.etReason.setVisibility(View.VISIBLE);
                binding.btnSubmit.setVisibility(View.VISIBLE);

                // Update summary text on reason card with patient's name and selected time
                if (binding.tvReasonSelectedTime != null) {
                    String who = patientName;
                    if (who == null || who.isEmpty()) {
                        who = "You";
                    } else {
                        int space = who.indexOf(' ');
                        if (space > 0) {
                            who = who.substring(0, space);
                        }
                    }
                    String summary = who + ", you selected " + timeLabel + " on " + selectedDayLabel + " for your appointment.";
                    binding.tvReasonSelectedTime.setText(summary);
                    binding.tvReasonSelectedTime.setVisibility(View.VISIBLE);
                }

                // Hide the generic instruction text on the reason card after a time is selected
                if (binding.tvReasonInstruction != null) {
                    binding.tvReasonInstruction.setVisibility(View.GONE);
                }

                // Automatically scroll to the Reason for Visit card so patient can type
                if (binding.scrollRoot != null && binding.cardReasonForVisit != null) {
                    binding.scrollRoot.post(() ->
                            binding.scrollRoot.smoothScrollTo(0, binding.cardReasonForVisit.getTop()));
                }
            }
        });
        binding.btnNextDay.setOnClickListener(v -> {
            // Move to next working / available day
            do {
                slotsDayCalendar.add(Calendar.DAY_OF_MONTH, 1);
            } while (!isDoctorWorkingOnDay(slotsDayCalendar));
            loadSlotsForCurrentDay();
        });
        binding.btnPrevDay.setOnClickListener(v -> {
            // Do not go before today
            Calendar today = Calendar.getInstance();
            today.set(Calendar.HOUR_OF_DAY, 0);
            today.set(Calendar.MINUTE, 0);
            today.set(Calendar.SECOND, 0);
            today.set(Calendar.MILLISECOND, 0);

            Calendar candidate = (Calendar) slotsDayCalendar.clone();
            // Move to previous working / available day, but not before today
            do {
                candidate.add(Calendar.DAY_OF_MONTH, -1);
                if (candidate.before(today)) {
                    Toast.makeText(this, "No previous available day", Toast.LENGTH_SHORT).show();
                    return;
                }
            } while (!isDoctorWorkingOnDay(candidate));

            slotsDayCalendar = candidate;
            loadSlotsForCurrentDay();
        });

        // Always show today's availability slots by default
        if (binding.layoutSlotsList != null) {
            binding.layoutSlotsList.setVisibility(View.VISIBLE);
        }
        if (binding.btnSeeAvailability != null) {
            binding.btnSeeAvailability.setVisibility(View.GONE);
        }
        // Load doctor's weekly availability and today's slots
        loadDoctorWeeklyAvailability();

        // Setup availability switch
        binding.switchSendAvailability.setOnCheckedChangeListener((buttonView, isChecked) -> {
            binding.layoutAvailability.setVisibility(isChecked ? View.VISIBLE : View.GONE);
            if (!isChecked) {
                selectedAvailabilityMillis = null;
                selectedDayLabel = null;
                binding.tvSelectedDayTime.setText("No availability selected");
            }
        });
        
        // Setup day & time selector
        binding.btnSelectDayTime.setOnClickListener(v -> showDayTimeDialog());

        // Request for visit button - shows the form
        binding.btnRequestVisit.setOnClickListener(v -> {
            // Show the form elements
            binding.layoutDoctorSlots.setVisibility(View.VISIBLE);
            // Show the card where patient can type reason for visit
            if (binding.cardReasonForVisit != null) {
                binding.cardReasonForVisit.setVisibility(View.VISIBLE);
            }
            binding.etReason.setVisibility(View.VISIBLE);
            binding.switchSendAvailability.setVisibility(View.VISIBLE);
            binding.btnSubmit.setVisibility(View.VISIBLE);
            
            // Hide the initial buttons
            binding.layoutInitialButtons.setVisibility(View.GONE);
        });

        // Request for prescription only button
        binding.btnRequestPrescriptionOnly.setOnClickListener(v -> {
            Intent intent = new Intent(this, RequestPrescriptionActivity.class);
            intent.putExtra(EXTRA_DOCTOR_ID, doctorId);
            intent.putExtra(EXTRA_DOCTOR_NAME, doctorName);
            intent.putExtra(EXTRA_DOCTOR_SPECIALIZATION, doctorSpecialization);
            intent.putExtra(EXTRA_DOCTOR_ADDRESS, doctorAddress);
            startActivity(intent);
        });

        binding.btnSubmit.setOnClickListener(v -> {
            // First validate reason, then navigate to pharmacy selection
            String reason = binding.etReason.getText().toString().trim();
            if (TextUtils.isEmpty(reason)) {
                binding.etReason.setError("Please describe your reason for visit");
                return;
            }
            // Patient MUST choose an availability time before submitting a visit request
            if (selectedAvailabilityMillis == null) {
                Toast.makeText(this, "Please select an available time slot before submitting your request.", Toast.LENGTH_LONG).show();
                return;
            }
            
            // Navigate to SelectPharmacyActivity
            Intent intent = new Intent(this, SelectPharmacyActivity.class);
            intent.putExtra(EXTRA_DOCTOR_ID, doctorId);
            intent.putExtra(EXTRA_DOCTOR_NAME, doctorName);
            intent.putExtra(EXTRA_DOCTOR_SPECIALIZATION, doctorSpecialization);
            intent.putExtra(EXTRA_DOCTOR_ADDRESS, doctorAddress);
            intent.putExtra(EXTRA_REASON, reason);
            if (selectedAvailabilityMillis != null) {
                intent.putExtra(EXTRA_AVAILABILITY_MILLIS, selectedAvailabilityMillis);
            }
            intent.putExtra(EXTRA_DAY_LABEL, selectedDayLabel);
            pharmacySelectionLauncher.launch(intent);
        });
    }
    
    // Load doctor's availabilityDays & availabilitySchedule from Firestore
    private void loadDoctorWeeklyAvailability() {
        db.collection("users").document(doctorId)
                .get()
                .addOnSuccessListener(snapshot -> {
                    if (snapshot != null && snapshot.exists()) {
                        Object daysObj = snapshot.get("availabilityDays");
                        if (daysObj instanceof List) {
                            //noinspection unchecked
                            availabilityDays = (List<String>) daysObj;
                        }
                        Object scheduleObj = snapshot.get("availabilitySchedule");
                        if (scheduleObj instanceof Map) {
                            //noinspection unchecked
                            availabilitySchedule = (Map<String, String>) scheduleObj;
                        }
                    }
                    loadSlotsForCurrentDay();
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error loading doctor availability", e);
                    loadSlotsForCurrentDay();
                });
    }

    private void loadSlotsForCurrentDay() {
        // Show which calendar day these hours belong to
        SimpleDateFormat sdf = new SimpleDateFormat("EEEE, dd MMM yyyy", Locale.getDefault());
        String dayLabel = sdf.format(slotsDayCalendar.getTime());
        binding.tvSlotsDayLabel.setText(dayLabel);

        // Update the card title based on selected day:
        // - Today: "Today's Availability"
        // - Other day: e.g. "Monday's Availability"
        if (binding.tvSlotsTitle != null) {
            Calendar today = Calendar.getInstance();
            Calendar slotsDay = (Calendar) slotsDayCalendar.clone();
            boolean isToday =
                    today.get(Calendar.YEAR) == slotsDay.get(Calendar.YEAR) &&
                    today.get(Calendar.DAY_OF_YEAR) == slotsDay.get(Calendar.DAY_OF_YEAR);

            if (isToday) {
                binding.tvSlotsTitle.setText("Today's Availability");
            } else {
                String dayName = new SimpleDateFormat("EEEE", Locale.getDefault())
                        .format(slotsDay.getTime()); // e.g. Monday
                String title = dayName + "'s Availability";
                binding.tvSlotsTitle.setText(title);
            }
        }

         // Check if doctor works this day
         if (!isDoctorWorkingOnDay(slotsDayCalendar)) {
             binding.tvSlotsInfo.setText("Doctor is not available on this day.");
             timeSlotAdapter.submitList(new ArrayList<>());
             return;
         } else {
             binding.tvSlotsInfo.setText("Below are 30-minute slots. Tap \"Look for next day\" to see other days.");
         }

        // Build 30-min slots for working hours
        long[] hours = getWorkingHoursForDay(slotsDayCalendar);
        if (hours == null) {
            timeSlotAdapter.submitList(new ArrayList<>());
            return;
        }
        long dayStart = hours[0];
        long dayEnd = hours[1];

        List<TimeSlotAdapter.TimeSlot> slots = new ArrayList<>();
        Calendar cal = (Calendar) slotsDayCalendar.clone();
        cal.setTimeInMillis(dayStart);
        while (cal.getTimeInMillis() < dayEnd) {
            long slotStart = cal.getTimeInMillis();
            cal.add(Calendar.MINUTE, 30);
            long slotEnd = cal.getTimeInMillis();
            if (slotEnd > dayEnd) break;

            TimeSlotAdapter.TimeSlot slot = new TimeSlotAdapter.TimeSlot();
            SimpleDateFormat tf = new SimpleDateFormat("h:mm a", Locale.getDefault());
            slot.label = tf.format(slotStart) + " - " + tf.format(slotEnd);
            slot.booked = false;
            slot.startMillis = slotStart;
            slot.bookedByName = null;
            slot.expired = false;
            slots.add(slot);
        }

        // Mark past time slots as expired only for the current (today) date
        Calendar todayCal = Calendar.getInstance();
        Calendar slotsDay = (Calendar) slotsDayCalendar.clone();
        boolean isToday =
                todayCal.get(Calendar.YEAR) == slotsDay.get(Calendar.YEAR) &&
                todayCal.get(Calendar.DAY_OF_YEAR) == slotsDay.get(Calendar.DAY_OF_YEAR);
        if (isToday) {
            long now = System.currentTimeMillis();
            for (TimeSlotAdapter.TimeSlot slot : slots) {
                long slotEnd = slot.startMillis + 30 * 60 * 1000L;
                if (slotEnd <= now) {
                    slot.expired = true;
                }
            }
        }

        // Now mark booked slots using all appointments for this doctor,
        // then filter by effective time that falls on this day.
        db.collection("appointments")
                .whereEqualTo("doctorId", doctorId)
                .get()
                .addOnSuccessListener(snapshot -> {
                    if (snapshot != null && !snapshot.isEmpty()) {
                        for (com.google.firebase.firestore.QueryDocumentSnapshot doc : snapshot) {
                            Long scheduled = doc.getLong("scheduledTime");
                            Long requested = doc.getLong("requestedAvailability");
                            String status = doc.getString("status");
                            String patientName = doc.getString("patientName");

                            // Decide which time to use: scheduledTime (for approved/completed) or requestedAvailability (for pending)
                            Long effectiveTime = null;
                            if (scheduled != null && !"PENDING".equals(status)) {
                                effectiveTime = scheduled;
                            } else if (requested != null) {
                                effectiveTime = requested;
                            }
                            if (effectiveTime == null) continue;

                            // Only consider appointments whose effective time is on this calendar day
                            if (effectiveTime < dayStart || effectiveTime >= dayEnd) {
                                continue;
                            }

                            // Skip cancelled / not-visit / cancelled-by-patient
                            if ("CANCELLED".equals(status) || "NOT_VISIT".equals(status)
                                    || "CANCELLED_BY_PATIENT".equals(status)) {
                                continue;
                            }
                            long scheduledStart = effectiveTime;
                            long scheduledEnd = scheduledStart + 30 * 60 * 1000L;
                            for (TimeSlotAdapter.TimeSlot slot : slots) {
                                long sStart = slot.startMillis;
                                long sEnd = sStart + 30 * 60 * 1000L;
                                if (scheduledStart < sEnd && scheduledEnd > sStart) {
                                    slot.booked = true;
                                    slot.bookedByName = patientName;
                                    break;
                                }
                            }
                        }
                    }
                    timeSlotAdapter.submitList(slots);
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error loading booked slots", e);
                    timeSlotAdapter.submitList(slots);
                });
    }

    private boolean isDoctorWorkingOnDay(Calendar cal) {
        if (availabilityDays == null || availabilityDays.isEmpty()) return true; // assume available
        int dayOfWeek = cal.get(Calendar.DAY_OF_WEEK);
        String key;
        switch (dayOfWeek) {
            case Calendar.MONDAY: key = "MONDAY"; break;
            case Calendar.TUESDAY: key = "TUESDAY"; break;
            case Calendar.WEDNESDAY: key = "WEDNESDAY"; break;
            case Calendar.THURSDAY: key = "THURSDAY"; break;
            case Calendar.FRIDAY: key = "FRIDAY"; break;
            case Calendar.SATURDAY: key = "SATURDAY"; break;
            case Calendar.SUNDAY:
            default: key = "SUNDAY"; break;
        }
        return availabilityDays.contains(key);
    }

    // Returns [startMillis, endMillis] for working hours on given day, or null
    private long[] getWorkingHoursForDay(Calendar dayCal) {
        Calendar startCal = (Calendar) dayCal.clone();
        Calendar endCal = (Calendar) dayCal.clone();
        int dow = dayCal.get(Calendar.DAY_OF_WEEK);
        String key;
        switch (dow) {
            case Calendar.MONDAY: key = "MONDAY"; break;
            case Calendar.TUESDAY: key = "TUESDAY"; break;
            case Calendar.WEDNESDAY: key = "WEDNESDAY"; break;
            case Calendar.THURSDAY: key = "THURSDAY"; break;
            case Calendar.FRIDAY: key = "FRIDAY"; break;
            case Calendar.SATURDAY: key = "SATURDAY"; break;
            case Calendar.SUNDAY:
            default: key = "SUNDAY"; break;
        }

        String range = null;
        if (availabilitySchedule != null && availabilitySchedule.containsKey(key)) {
            range = availabilitySchedule.get(key);
        }
        try {
            if (range != null && range.contains("-")) {
                String[] parts = range.split("-");
                SimpleDateFormat tf = new SimpleDateFormat("h:mm a", Locale.getDefault());
                java.util.Date startTime = tf.parse(parts[0].trim());
                java.util.Date endTime = tf.parse(parts[1].trim());

                Calendar tmpStart = Calendar.getInstance();
                Calendar tmpEnd = Calendar.getInstance();
                if (startTime != null) {
                    tmpStart.setTime(startTime);
                }
                if (endTime != null) {
                    tmpEnd.setTime(endTime);
                }

                // Copy parsed hour/minute into the target day, keeping year/month/day from dayCal
                startCal.set(Calendar.HOUR_OF_DAY, tmpStart.get(Calendar.HOUR_OF_DAY));
                startCal.set(Calendar.MINUTE, tmpStart.get(Calendar.MINUTE));
                endCal.set(Calendar.HOUR_OF_DAY, tmpEnd.get(Calendar.HOUR_OF_DAY));
                endCal.set(Calendar.MINUTE, tmpEnd.get(Calendar.MINUTE));

                // If admin-entered end time is before or equal to start time, fall back to safe defaults
                if (!endCal.after(startCal)) {
                    if (dow == Calendar.SUNDAY) {
                        startCal.set(Calendar.HOUR_OF_DAY, 11);
                        startCal.set(Calendar.MINUTE, 0);
                        endCal.set(Calendar.HOUR_OF_DAY, 17);
                        endCal.set(Calendar.MINUTE, 0);
                    } else {
                        startCal.set(Calendar.HOUR_OF_DAY, 9);
                        startCal.set(Calendar.MINUTE, 0);
                        endCal.set(Calendar.HOUR_OF_DAY, 17);
                        endCal.set(Calendar.MINUTE, 30);
                    }
                }
            } else {
                // Fallback defaults when no custom range is set
                if (dow == Calendar.SUNDAY) {
                    startCal.set(Calendar.HOUR_OF_DAY, 11);
                    startCal.set(Calendar.MINUTE, 0);
                    endCal.set(Calendar.HOUR_OF_DAY, 17);
                    endCal.set(Calendar.MINUTE, 0);
                } else {
                    startCal.set(Calendar.HOUR_OF_DAY, 9);
                    startCal.set(Calendar.MINUTE, 0);
                    endCal.set(Calendar.HOUR_OF_DAY, 17);
                    endCal.set(Calendar.MINUTE, 30);
                }
            }
            startCal.set(Calendar.SECOND, 0);
            startCal.set(Calendar.MILLISECOND, 0);
            endCal.set(Calendar.SECOND, 0);
            endCal.set(Calendar.MILLISECOND, 0);
            return new long[]{startCal.getTimeInMillis(), endCal.getTimeInMillis()};
        } catch (Exception e) {
            Log.e(TAG, "Error parsing working hours", e);
            return null;
        }
    }

    private void checkDoctorAvailability() {
        long currentTime = System.currentTimeMillis();
        // Calculate today's start
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        long todayStart = cal.getTimeInMillis();
        
        // Check if doctor has an approved leave for TODAY.
        db.collection("leaves")
                .whereEqualTo("doctorId", doctorId)
                .whereGreaterThanOrEqualTo("leaveDate", todayStart)
                .whereLessThan("leaveDate", todayStart + 24 * 60 * 60 * 1000L)
                .get()
                .addOnSuccessListener(snapshot -> {
                    boolean isOnLeaveToday = false;
                    if (snapshot != null && !snapshot.isEmpty()) {
                        for (com.google.firebase.firestore.QueryDocumentSnapshot doc : snapshot) {
                            Long leaveDate = doc.getLong("leaveDate");
                            String status = doc.getString("status");
                            if (leaveDate != null && leaveDate >= todayStart && "APPROVED".equals(status)) {
                                isOnLeaveToday = true;
                                break;
                            }                            
                        }
                    }
                    
                    if (isOnLeaveToday) {
                        Toast.makeText(this, "This doctor is on leave today and cannot take new appointments.", Toast.LENGTH_LONG).show();
                        finish();
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error checking doctor availability", e);
                    // Continue anyway if check fails
                });
    }
    
    private void showDayTimeDialog() {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_select_day_time, null);
        android.widget.TimePicker timePicker = dialogView.findViewById(R.id.timePicker);
        android.widget.DatePicker datePicker = dialogView.findViewById(R.id.datePicker);

        timePicker.setIs24HourView(false);
        // Set spinner mode programmatically (API 24+)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
            try {
                java.lang.reflect.Method method = timePicker.getClass().getMethod("setTimePickerMode", int.class);
                method.invoke(timePicker, 1); // 1 = SPINNER mode
            } catch (Exception e) {
                // If reflection fails, use default mode
                Log.d(TAG, "Could not set time picker to spinner mode", e);
            }
        }

        Calendar today = Calendar.getInstance();
        datePicker.setMinDate(today.getTimeInMillis());

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Select Day & Time")
                .setView(dialogView)
                .setPositiveButton("Save", null)
                .setNegativeButton("Cancel", (d, which) -> d.dismiss())
                .create();

        dialog.setOnShowListener(d -> {
            android.widget.Button positive = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            positive.setOnClickListener(btn -> {
                int year = datePicker.getYear();
                int month = datePicker.getMonth();
                int day = datePicker.getDayOfMonth();

                int hour = timePicker.getHour();
                int minute = timePicker.getMinute();

                Calendar selectedCal = Calendar.getInstance();
                selectedCal.set(year, month, day, hour, minute, 0);
                selectedCal.set(Calendar.MILLISECOND, 0);

                if (!isWithinAllowedHours(selectedCal)) {
                    boolean isSunday = selectedCal.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY;
                    String hours = isSunday ? "11:00 AM - 5:30 PM" : "9:00 AM - 5:30 PM";
                    Toast.makeText(this, "Please select a time within " + hours, Toast.LENGTH_LONG).show();
                    return;
                }

                // Before saving selection, check if doctor has approved leave on this date
                Calendar dayStartCal = (Calendar) selectedCal.clone();
                dayStartCal.set(Calendar.HOUR_OF_DAY, 0);
                dayStartCal.set(Calendar.MINUTE, 0);
                dayStartCal.set(Calendar.SECOND, 0);
                dayStartCal.set(Calendar.MILLISECOND, 0);
                long dayStart = dayStartCal.getTimeInMillis();
                long dayEnd = dayStart + 24 * 60 * 60 * 1000L;

                db.collection("leaves")
                        .whereEqualTo("doctorId", doctorId)
                        .whereGreaterThanOrEqualTo("leaveDate", dayStart)
                        .whereLessThan("leaveDate", dayEnd)
                        .get()
                        .addOnSuccessListener(snapshot -> {
                            if (snapshot != null && !snapshot.isEmpty()) {
                                boolean hasApprovedLeave = false;
                                for (com.google.firebase.firestore.QueryDocumentSnapshot doc : snapshot) {
                                    String status = doc.getString("status");
                                    if ("APPROVED".equals(status)) {
                                        hasApprovedLeave = true;
                                        break;
                                    }
                                }
                                if (hasApprovedLeave) {
                                    Toast.makeText(this, "Doctor is on leave on this day. Please choose another day.", Toast.LENGTH_LONG).show();
                                    // Do not close dialog; let patient pick another day
                                    return;
                                }
                            }                            

                            availabilityCalendar = selectedCal;
                            selectedAvailabilityMillis = selectedCal.getTimeInMillis();
                            selectedDayLabel = new SimpleDateFormat("EEEE, dd MMM yyyy", Locale.getDefault())
                                    .format(selectedCal.getTime());
                            String timeLabel = new SimpleDateFormat("h:mm a", Locale.getDefault())
                                    .format(selectedCal.getTime());

                            binding.tvSelectedDayTime.setText("Selected: " + selectedDayLabel + " at " + timeLabel);
                            dialog.dismiss();
                        })
                        .addOnFailureListener(e1 -> {
                            Log.e(TAG, "Error checking leave for selected day", e1);
                            // If check fails, keep dialog open and let user try again / pick another time
                            Toast.makeText(this, "Could not verify doctor's leave for this day. Please try again.", Toast.LENGTH_LONG).show();
                        });
            });
        });

        dialog.show();
    }

    private boolean isWithinAllowedHours(Calendar cal) {
        int dayOfWeek = cal.get(Calendar.DAY_OF_WEEK);
        int hour = cal.get(Calendar.HOUR_OF_DAY);
        int minute = cal.get(Calendar.MINUTE);

        if (dayOfWeek == Calendar.SUNDAY) {
            // Sunday: 11:00 AM - 5:30 PM (17:30)
            return (hour > 11 || (hour == 11 && minute >= 0)) &&
                    (hour < 17 || (hour == 17 && minute <= 30));
        } else {
            // Monday - Saturday: 9:00 AM - 5:30 PM
            return (hour > 9 || (hour == 9 && minute >= 0)) &&
                    (hour < 17 || (hour == 17 && minute <= 30));
        }
    }

    private void submitAppointmentWithPharmacy() {
        String reason = binding.etReason.getText().toString().trim();
        if (TextUtils.isEmpty(reason)) {
            binding.etReason.setError("Please describe your reason for visit");
            return;
        }
        
        if (selectedPharmacyId == null || selectedPharmacyName == null) {
            Toast.makeText(this, "Please select a pharmacy", Toast.LENGTH_SHORT).show();
            return;
        }

        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser == null) {
            Toast.makeText(this, "Not logged in", Toast.LENGTH_SHORT).show();
            return;
        }

        binding.btnSubmit.setEnabled(false);

        db.collection("users").document(currentUser.getUid())
                .get()
                .addOnSuccessListener(snapshot -> {
                    AppointmentModel model = new AppointmentModel();
                    model.patientId = currentUser.getUid();
                    model.patientName = snapshot.getString("name");
                    if (TextUtils.isEmpty(model.patientName)) {
                        model.patientName = currentUser.getEmail();
                    }
                    model.doctorId = doctorId;
                    model.doctorName = doctorName;
                    model.specialization = doctorSpecialization;
                    model.reason = reason;
                    model.reasonForVisit = reason; // Store detailed reason
                    model.status = "PENDING";
                    model.createdAt = System.currentTimeMillis();
                    model.scheduledTime = null; // Will be set by doctor
                    model.requestedDay = selectedDayLabel;
                    
                    // Store requested availability if switch is enabled and selection exists
                    if (binding.switchSendAvailability.isChecked() && selectedAvailabilityMillis != null) {
                        model.requestedAvailability = selectedAvailabilityMillis;
                    } else {
                        model.requestedAvailability = null;
                        model.requestedDay = null;
                    }
                    
                    model.doctorAddress = doctorAddress != null ? doctorAddress : "";
                    
                    // Store selected pharmacy information
                    model.pharmacyId = selectedPharmacyId;
                    model.pharmacyName = selectedPharmacyName;
                    model.pharmacyAddress = selectedPharmacyAddress != null ? selectedPharmacyAddress : "";

                    db.collection("appointments").add(model.toMap())
                            .addOnSuccessListener(ref -> {
                                Toast.makeText(this, "Appointment request sent", Toast.LENGTH_SHORT).show();
                                // After booking (and choosing pharmacy), return patient to home dashboard
                                Intent intent = new Intent(this, PatientDashboardActivity.class);
                                intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
                                startActivity(intent);
                                finish();
                            })
                            .addOnFailureListener(e -> {
                                binding.btnSubmit.setEnabled(true);
                                Toast.makeText(this, "Failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                            });
                })
                .addOnFailureListener(e -> {
                    binding.btnSubmit.setEnabled(true);
                    Toast.makeText(this, "Failed to load profile", Toast.LENGTH_SHORT).show();
                });
    }
}

