import 'package:flutter/material.dart';

import 'screens/app_shell.dart';

class ZadAlMaadApp extends StatelessWidget {
  const ZadAlMaadApp({super.key});

  static const Color navy = Color(0xFF093070);
  static const Color blue = Color(0xFF1167CF);
  static const Color blueLight = Color(0xFFE7F6FF);
  static const Color gold = Color(0xFF CDA44F);
  static const Color ink = Color(0xFF223143);
  static const Color muted = Color(0xFF748494);
  static const Color pageBackground = Color(0xFFF4FAFD);

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'زادالمعاد',
      debugShowCheckedModeBanner: false,
      theme: ThemeData(
        useMaterial3: false,
        scaffoldBackgroundColor: pageBackground,
        fontFamily: 'Sahel',
        colorScheme: ColorScheme.fromSeed(seedColor: navy, primary: navy),
        appBarTheme: const AppBarTheme(
          backgroundColor: navy,
          foregroundColor: Colors.white,
          centerTitle: true,
          elevation: 0,
        ),
      ),
      home: const AppShell(),
    );
  }
}
