package com.app1.makemedicalappointment;

import android.content.Context;
import android.text.SpannableString;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.app1.makemedicalappointment.model.PrescriptionModel;
import com.app1.makemedicalappointment.util.DoctorNameFormatter;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Small helper to reuse the PharmacyDashboardActivity prescription details dialog
 * from multiple pharmacy screens (home + updated).
 */
public class PharmacyDashboardActivityHelper {

    private final Context context;
    private final FirebaseFirestore db;
    private final FirebaseAuth auth;

    public PharmacyDashboardActivityHelper(Context context, FirebaseFirestore db, FirebaseAuth auth) {
        this.context = context;
        this.db = db;
        this.auth = auth;
    }

    public void showPrescriptionDetailsDialog(PrescriptionModel prescription) {
        if (!(context instanceof android.app.Activity)) return;

        View dialogView = LayoutInflater.from(context).inflate(R.layout.dialog_prescription_details, null);

        TextView tvPatientInfo = dialogView.findViewById(R.id.tvPatientInfo);
        TextView tvDoctorInfo = dialogView.findViewById(R.id.tvDoctorInfo);
        TextView tvIssuedOn = dialogView.findViewById(R.id.tvIssuedOn);
        TextView tvStatus = dialogView.findViewById(R.id.tvStatus);
        TextView tvMedications = dialogView.findViewById(R.id.tvMedications);
        TextView tvUpdatedBanner = dialogView.findViewById(R.id.tvUpdatedBanner);
        Button btnPrint = dialogView.findViewById(R.id.btnPrint);
        Button btnMarkFulfilled = dialogView.findViewById(R.id.btnMarkFulfilled);
        TextView btnClose = dialogView.findViewById(R.id.btnClose);
        ImageButton btnDownload = dialogView.findViewById(R.id.btnDownload);
        LinearLayout layoutPatientMessage = dialogView.findViewById(R.id.layoutPatientMessage);
        TextView tvPatientMessage = dialogView.findViewById(R.id.tvPatientMessage);

        if (tvUpdatedBanner != null) {
            tvUpdatedBanner.setVisibility(prescription.updated ? View.VISIBLE : View.GONE);
        }

        // Patient / doctor text
        String patientName = prescription.patientName != null ? prescription.patientName : "Unknown";
        String doctorName = prescription.doctorName != null ? prescription.doctorName : "Unknown";
        tvPatientInfo.setText("Patient: " + patientName + " (Patient)");

        String formattedDoctorNameStr = doctorName;
        if (formattedDoctorNameStr != null && !formattedDoctorNameStr.startsWith("Dr.") && !formattedDoctorNameStr.startsWith("Dr ")) {
            if (formattedDoctorNameStr.startsWith("Mr. ")) {
                formattedDoctorNameStr = formattedDoctorNameStr.substring(4);
            } else if (formattedDoctorNameStr.startsWith("Mrs. ")) {
                formattedDoctorNameStr = formattedDoctorNameStr.substring(5);
            }
            formattedDoctorNameStr = "Dr. " + formattedDoctorNameStr;
        }
        SpannableString formattedDoctorName = DoctorNameFormatter.formatDoctorNameWithBadge(context, formattedDoctorNameStr);
        String prefix = "Doctor: ";
        String suffix = " (Doctor)";
        String fullTextStr = prefix + formattedDoctorNameStr + suffix;
        SpannableString fullText = new SpannableString(fullTextStr);
        Object[] spans = formattedDoctorName.getSpans(0, formattedDoctorName.length(), Object.class);
        for (Object span : spans) {
            int spanStart = formattedDoctorName.getSpanStart(span);
            int spanEnd = formattedDoctorName.getSpanEnd(span);
            int flags = formattedDoctorName.getSpanFlags(span);
            fullText.setSpan(span, prefix.length() + spanStart, prefix.length() + spanEnd, flags);
        }
        tvDoctorInfo.setText(fullText);

        SimpleDateFormat dateFormat = new SimpleDateFormat("MM/dd/yyyy", Locale.getDefault());
        tvIssuedOn.setText("Issued On: " + dateFormat.format(new Date(prescription.issuedAt)));

        String status = prescription.status != null ? prescription.status : "PENDING";
        tvStatus.setText(status);
        if ("FULFILLED".equalsIgnoreCase(status)) {
            tvStatus.setTextColor(context.getResources().getColor(R.color.ml_green_600, context.getTheme()));
            btnMarkFulfilled.setEnabled(false);
            btnMarkFulfilled.setText("Already Fulfilled");
        } else {
            tvStatus.setTextColor(context.getResources().getColor(R.color.ml_orange_600, context.getTheme()));
        }

        // Patient message
        if (layoutPatientMessage != null && tvPatientMessage != null) {
            if (prescription.showMessageToPharmacy && prescription.patientMessage != null && !prescription.patientMessage.trim().isEmpty()) {
                layoutPatientMessage.setVisibility(View.VISIBLE);
                tvPatientMessage.setText(prescription.patientMessage);
            } else {
                layoutPatientMessage.setVisibility(View.GONE);
            }
        }

        // Medications
        StringBuilder medsText = new StringBuilder();
        if (prescription.medications != null && !prescription.medications.isEmpty()) {
            for (PrescriptionModel.Medication med : prescription.medications) {
                if (medsText.length() > 0) medsText.append("\n");
                medsText.append(med.name);
                if (med.dosage != null && !med.dosage.isEmpty()) {
                    medsText.append(" - ").append(med.dosage);
                }
                if (med.duration != null && !med.duration.isEmpty()) {
                    medsText.append(" (").append(med.duration).append(")");
                }
            }
        } else {
            medsText.append("No medications");
        }
        tvMedications.setText(medsText.toString());

        AlertDialog dialog = new AlertDialog.Builder(context)
                .setView(dialogView)
                .setCancelable(true)
                .create();

        if (btnDownload != null) {
            btnDownload.setOnClickListener(v -> {
                if (context instanceof PharmacyDashboardActivity) {
                    ((PharmacyDashboardActivity) context).downloadPrescription(prescription);
                } else {
                    Toast.makeText(context, "Download only available from dashboard", Toast.LENGTH_SHORT).show();
                }
            });
        }

        btnPrint.setOnClickListener(v -> {
            if (context instanceof PharmacyDashboardActivity) {
                ((PharmacyDashboardActivity) context).printPrescription(prescription);
            } else {
                Toast.makeText(context, "Print only available from dashboard", Toast.LENGTH_SHORT).show();
            }
        });

        if (!"FULFILLED".equalsIgnoreCase(status)) {
            btnMarkFulfilled.setOnClickListener(v -> {
                if (context instanceof PharmacyDashboardActivity) {
                    ((PharmacyDashboardActivity) context).markAsFulfilled(prescription);
                } else {
                    Toast.makeText(context, "Mark as fulfilled only available from dashboard", Toast.LENGTH_SHORT).show();
                }
                dialog.dismiss();
            });
        }

        if (btnClose != null) {
            btnClose.setOnClickListener(v -> dialog.dismiss());
        }

        dialog.show();
    }
}

