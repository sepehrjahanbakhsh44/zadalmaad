import 'package:flutter/material.dart';

import 'screens/home_screen.dart';

class ZadAlMaadApp extends StatelessWidget {
  const ZadAlMaadApp({super.key});

  static const Color navy = Color(0xFF082785);
  static const Color pageBackground = Color(0xFFEFF4FF);

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'زادالمعاد',
      debugShowCheckedModeBanner: false,
      theme: ThemeData(
        useMaterial3: false,
        scaffoldBackgroundColor: pageBackground,
        fontFamily: 'Sahel',
        colorScheme: ColorScheme.fromSeed(
          seedColor: navy,
          primary: navy,
          surface: Colors.white,
        ),
      ),
      home: const HomeScreen(),
    );
  }
}
