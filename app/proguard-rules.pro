# Add project specific ProGuard rules here.

# PDFBox Android (PDF Password Protection)
-keep class com.tom_roush.pdfbox.** { *; }
-dontwarn com.tom_roush.pdfbox.**
-dontwarn org.bouncycastle.**
-dontwarn javax.xml.**
