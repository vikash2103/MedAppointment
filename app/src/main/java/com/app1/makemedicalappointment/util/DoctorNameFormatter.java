package com.app1.makemedicalappointment.util;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ImageSpan;

import androidx.core.content.ContextCompat;

import com.app1.makemedicalappointment.R;

public class DoctorNameFormatter {
    
    /**
     * Formats doctor name with verified badge icon if name doesn't contain brackets
     * @param context The context to get resources
     * @param doctorName The doctor name to format
     * @return SpannableString with verified badge icon if applicable, or plain text
     */
    public static SpannableString formatDoctorNameWithBadge(Context context, String doctorName) {
        if (doctorName == null || doctorName.isEmpty()) {
            return new SpannableString("Unknown Doctor");
        }
        
        // Log the input for debugging
        android.util.Log.d("DoctorNameFormatter", "🔍 INPUT: '" + doctorName + "' | Length: " + doctorName.length());
        
        // Clean the name - remove any leading/trailing whitespace
        String cleanName = doctorName.trim();
        
        // Remove any invisible characters or special encoding issues
        cleanName = cleanName.replaceAll("[\\u200B-\\u200D\\uFEFF]", ""); // Remove zero-width characters
        cleanName = cleanName.replaceAll("\\s+", " "); // Normalize whitespace
        
        // Log after cleaning
        android.util.Log.d("DoctorNameFormatter", "🧹 CLEANED: '" + cleanName + "' | Length: " + cleanName.length());
        
        // Extract name part (without specialist in brackets) and specialist part
        String namePart = cleanName;
        String specialistPart = "";
        
        // Find the last occurrence of "(" to handle cases like "Dr. Name (verified) (Specialist)"
        int lastBracketIndex = cleanName.lastIndexOf("(");
        if (lastBracketIndex != -1) {
            // Check if there's a closing bracket
            int closingBracket = cleanName.indexOf(")", lastBracketIndex);
            if (closingBracket != -1 && closingBracket > lastBracketIndex) {
                // Extract the part in brackets
                String bracketContent = cleanName.substring(lastBracketIndex + 1, closingBracket).trim();
                // If it's short (likely a specialist) and doesn't contain "verified" or "badge"
                // Also check it's not empty and doesn't contain nested brackets
                if (bracketContent.length() > 0 && 
                    bracketContent.length() < 50 && 
                    !bracketContent.toLowerCase().contains("verified") && 
                    !bracketContent.toLowerCase().contains("badge") &&
                    !bracketContent.contains("(") &&
                    !bracketContent.contains(")")) {
                    namePart = cleanName.substring(0, lastBracketIndex).trim();
                    specialistPart = cleanName.substring(lastBracketIndex);
                    android.util.Log.d("DoctorNameFormatter", "Bracket detected - Name: '" + namePart + "' | Specialist: '" + specialistPart + "'");
                } else {
                    android.util.Log.d("DoctorNameFormatter", "Bracket content rejected: '" + bracketContent + "'");
                }
            }
        }
        
        // Ensure namePart is not empty after processing
        if (namePart == null || namePart.isEmpty()) {
            namePart = cleanName;
            specialistPart = "";
        }
        
        // Additional safety check: if namePart still contains brackets, extract it properly
        if (namePart.contains("(") && !specialistPart.isEmpty()) {
            // This shouldn't happen, but handle it just in case
            int bracketIdx = namePart.indexOf("(");
            if (bracketIdx > 0) {
                specialistPart = namePart.substring(bracketIdx) + " " + specialistPart;
                namePart = namePart.substring(0, bracketIdx).trim();
            }
        }
        
        // Final safety: ensure namePart is not empty
        if (namePart == null || namePart.trim().isEmpty()) {
            namePart = cleanName;
            specialistPart = "";
        }
        namePart = namePart.trim();
        
        // Always add verified badge at the END of the name (after specialist if present)
        try {
            // Use ContextCompat to get the drawable
            Drawable badgeDrawable = ContextCompat.getDrawable(context, R.drawable.ic_verified_badge);
            if (badgeDrawable == null) {
                android.util.Log.e("DoctorNameFormatter", "✗ Badge drawable is NULL - check ic_verified_badge.xml");
                return new SpannableString(doctorName);
            }
            
            // Set size for the badge icon (20dp for better visibility and compatibility)
            float density = context.getResources().getDisplayMetrics().density;
            int size = (int) (20 * density);
            // Ensure drawable has proper bounds
            badgeDrawable.setBounds(0, 0, size, size);
            
            // Convert drawable to Bitmap for more reliable ImageSpan rendering
            Bitmap badgeBitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(badgeBitmap);
            badgeDrawable.draw(canvas);
            
            // Create spannable string with name, specialist (if any), then badge at the END
            // Format: "Name (Specialist) [BADGE]" or "Name [BADGE]" if no specialist
            String fullText;
            int badgeStart, badgeEnd;
            
            if (specialistPart.isEmpty()) {
                // No specialist, add badge at the end: "Name [BADGE]"
                fullText = namePart + " ";
                badgeStart = namePart.length();
                badgeEnd = namePart.length() + 1;
            } else {
                // Has specialist, add badge at the end: "Name (Specialist) [BADGE]"
                fullText = namePart + " " + specialistPart + " ";
                badgeStart = fullText.length() - 1; // Last character (the space)
                badgeEnd = fullText.length();
            }
            
            SpannableString spannable = new SpannableString(fullText);
            
            // Create ImageSpan with Bitmap and CENTER alignment for better visibility
            ImageSpan imageSpan = new ImageSpan(context, badgeBitmap, ImageSpan.ALIGN_CENTER);
            
            // Set span on the space character at the end
            try {
                if (badgeStart >= 0 && badgeEnd <= spannable.length() && badgeEnd > badgeStart) {
                    spannable.setSpan(imageSpan, badgeStart, badgeEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    android.util.Log.d("DoctorNameFormatter", "✓ Badge SUCCESS - Input: '" + doctorName + "' | Name: '" + namePart + "' | Specialist: '" + specialistPart + "' | Position: " + badgeStart + "-" + badgeEnd + " | FullText: '" + fullText + "' | Length: " + spannable.length());
                    return spannable;
                } else {
                    android.util.Log.e("DoctorNameFormatter", "✗ Badge position INVALID: " + badgeStart + "-" + badgeEnd + " for text length: " + spannable.length());
                }
            } catch (Exception e) {
                android.util.Log.e("DoctorNameFormatter", "✗ Error setting span: " + e.getMessage(), e);
            }
        } catch (Exception e) {
            // If icon loading fails, return plain text
            android.util.Log.e("DoctorNameFormatter", "✗ EXCEPTION loading badge: " + e.getMessage(), e);
            e.printStackTrace();
            return new SpannableString(doctorName);
        }
        
        android.util.Log.w("DoctorNameFormatter", "⚠ Falling back to plain text for: '" + doctorName + "'");
        return new SpannableString(doctorName);
    }
    
    /**
     * Formats pharmacy name with verified badge icon at the end
     * @param context The context to get resources
     * @param pharmacyName The pharmacy name to format
     * @return SpannableString with verified badge icon at the end
     */
    public static SpannableString formatPharmacyNameWithBadge(Context context, String pharmacyName) {
        if (pharmacyName == null || pharmacyName.isEmpty()) {
            return new SpannableString("Unknown Pharmacy");
        }
        
        // Always add verified badge at the end for all pharmacy names
        try {
            // Use ContextCompat to get the drawable
            Drawable badgeDrawable = ContextCompat.getDrawable(context, R.drawable.ic_verified_badge);
            if (badgeDrawable != null) {
                // Set size for the badge icon (22dp for better visibility)
                float density = context.getResources().getDisplayMetrics().density;
                int size = (int) (22 * density);
                badgeDrawable.setBounds(0, 0, size, size);
                
                // Create spannable string with name and icon at the end
                // Use a space character that will be replaced by the image
                SpannableString spannable = new SpannableString(pharmacyName + " ");
                // Use ALIGN_BOTTOM for better text alignment
                ImageSpan imageSpan = new ImageSpan(badgeDrawable, ImageSpan.ALIGN_BOTTOM);
                // Set span on the last character (the space after the name)
                int lastIndex = spannable.length() - 1;
                spannable.setSpan(imageSpan, lastIndex, spannable.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                
                android.util.Log.d("DoctorNameFormatter", "Badge added to pharmacy: " + pharmacyName);
                return spannable;
            } else {
                android.util.Log.e("DoctorNameFormatter", "Badge drawable is null - make sure ic_verified_badge.xml exists in res/drawable");
            }
        } catch (Exception e) {
            // If icon loading fails, return plain text
            android.util.Log.e("DoctorNameFormatter", "Error loading badge icon: " + e.getMessage(), e);
            e.printStackTrace();
            return new SpannableString(pharmacyName);
        }
        
        return new SpannableString(pharmacyName);
    }
}

