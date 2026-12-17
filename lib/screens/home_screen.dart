import 'package:flutter/material.dart';

import '../app.dart';

class HomeScreen extends StatelessWidget {
  const HomeScreen({super.key});

  static const Color navy = Color(0xFF082071);
  static const Color blue = Color(0xFF1875F4);
  static const Color pageBackground = ZadAlMaadApp.pageBackground;

  @override
  Widget build(BuildContext context) {
    return Directionality(
      textDirection: TextDirection.rtl,
      child: Scaffold(
        backgroundColor: pageBackground,
        body: SafeArea(
          bottom: false,
          child: Column(
            children: [
              Expanded(
                child: ListView(
                  padding: const EdgeInsets.fromLTRB(16, 0, 16, 12),
                  children: const [
                    _HomeHeader(),
                    SizedBox(height: 2),
                    _CategoryShortcuts(),
                    SizedBox(height: 2),
                    _DailyVerseCard(),
                    SizedBox(height: 20),
                    _AssistantBanner(),
                    SizedBox(height: 12),
                  ],
                ),
              ),
              const _BottomNavigation(),
            ],
          ),
        ),
      ),
    );
  }
}

class _HomeHeader extends StatelessWidget {
  const _HomeHeader();

  @override
  Widget build(BuildContext context) {
    return SizedBox(
      height: 205,
      child: ClipPath(
        clipper: _HeaderShapeClipper(),
        child: Stack(
          fit: StackFit.expand,
          children: [
            const DecoratedBox(
              decoration: BoxDecoration(
                gradient: LinearGradient(
                  begin: Alignment.topLeft,
                  end: Alignment.bottomRight,
                  colors: [
                    Color(0xFF031746),
                    Color(0xFF07377F),
                    Color(0xFF06245D),
                  ],
                ),
              ),
            ),
            const CustomPaint(painter: _HeaderOrnamentPainter()),
            Positioned.fill(
              child: CustomPaint(painter: _HeaderGoldFramePainter()),
            ),
            Padding(
              padding: const EdgeInsets.fromLTRB(14, 18, 14, 30),
              child: Column(
                children: [
                  Expanded(
                    child: Stack(
                      alignment: Alignment.center,
                      children: [
                        const Padding(
                          padding: EdgeInsets.symmetric(horizontal: 88),
                          child: Column(
                            mainAxisAlignment: MainAxisAlignment.center,
                            mainAxisSize: MainAxisSize.min,
                            children: [
                              Text(
                                'زادالمعاد',
                                textAlign: TextAlign.center,
                                style: TextStyle(
                                  fontFamily: 'Lalezar',
                                  fontSize: 29,
                                  height: 1.35,
                                  color: Colors.white,
                                ),
                              ),
                              SizedBox(height: 1),
                              Text(
                                'همراه معنوی زندگی',
                                textAlign: TextAlign.center,
                                style: TextStyle(
                                  fontFamily: 'Sahel',
                                  fontSize: 14,
                                  fontWeight: FontWeight.w900,
                                  color: Color(0xFFF4F6FF),
                                ),
                              ),
                            ],
                          ),
                        ),
                        Align(
                          alignment: Alignment.centerRight,
                          child: _HeaderSettingsAction(
                            onTap: () => _showNotMigrated(context, 'تنظیمات'),
                          ),
                        ),
                        Align(
                          alignment: Alignment.centerLeft,
                          child: _HeaderSearchAction(
                            onTap: () => _showNotMigrated(context, 'جستجو'),
                          ),
                        ),
                        Align(
                          alignment: Alignment.centerRight,
                          child: Padding(
                            padding: const EdgeInsets.only(right: 55),
                            child: _HeaderLanguageAction(
                              onTap: () => _showNotMigrated(context, 'انتخاب زبان'),
                            ),
                          ),
                        ),
                      ],
                    ),
                  ),
                  const SizedBox(height: 3),
                ],
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class _HeaderSettingsAction extends StatelessWidget {
  const _HeaderSettingsAction({required this.onTap});
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) => _HeaderCircleAction(
        description: 'تنظیمات',
        onTap: onTap,
        child: const Icon(Icons.settings, color: Colors.white, size: 29),
      );
}

class _HeaderSearchAction extends StatelessWidget {
  const _HeaderSearchAction({required this.onTap});
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) => _HeaderCircleAction(
        description: 'جستجو',
        onTap: onTap,
        child: const Icon(Icons.search, color: Colors.white, size: 34),
      );
}

class _HeaderLanguageAction extends StatelessWidget {
  const _HeaderLanguageAction({required this.onTap});
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    return Semantics(
      button: true,
      label: 'انتخاب زبان',
      child: Material(
        color: Colors.transparent,
        child: InkWell(
          onTap: onTap,
          borderRadius: BorderRadius.circular(32),
          child: Container(
            height: 48,
            padding: const EdgeInsets.symmetric(horizontal: 12),
            decoration: BoxDecoration(
              color: const Color(0x18000000),
              borderRadius: BorderRadius.circular(32),
              border: Border.all(color: const Color(0xFFE5C77A), width: 2),
            ),
            child: const Row(
              mainAxisSize: MainAxisSize.min,
              children: [
                Text(
                  'فا',
                  style: TextStyle(
                    fontFamily: 'Sahel',
                    color: Colors.white,
                    fontSize: 19,
                    fontWeight: FontWeight.w900,
                  ),
                ),
                SizedBox(width: 5),
                Icon(Icons.arrow_drop_down, color: Colors.white, size: 25),
              ],
            ),
          ),
        ),
      ),
    );
  }
}

class _HeaderCircleAction extends StatelessWidget {
  const _HeaderCircleAction({
    required this.description,
    required this.onTap,
    required this.child,
  });

  final String description;
  final VoidCallback onTap;
  final Widget child;

  @override
  Widget build(BuildContext context) {
    return Semantics(
      button: true,
      label: description,
      child: Material(
        color: Colors.transparent,
        child: InkWell(
          onTap: onTap,
          customBorder: const CircleBorder(),
          child: Container(
            width: 54,
            height: 54,
            alignment: Alignment.center,
            decoration: BoxDecoration(
              shape: BoxShape.circle,
              color: const Color(0x19000000),
              border: Border.all(color: const Color(0xFFE5C77A), width: 2),
            ),
            child: child,
          ),
        ),
      ),
    );
  }
}

class _HeaderShapeClipper extends CustomClipper<Path> {
  @override
  Path getClip(Size size) {
    return Path()
      ..moveTo(0, 0)
      ..lineTo(size.width, 0)
      ..lineTo(size.width, size.height - 30)
      ..quadraticBezierTo(
        size.width * 0.72,
        size.height + 5,
        size.width * 0.5,
        size.height - 2,
      )
      ..quadraticBezierTo(
        size.width * 0.28,
        size.height + 5,
        0,
        size.height - 30,
      )
      ..close();
  }

  @override
  bool shouldReclip(covariant CustomClipper<Path> oldClipper) => false;
}

class _HeaderGoldFramePainter extends CustomPainter {
  const _HeaderGoldFramePainter();

  @override
  void paint(Canvas canvas, Size size) {
    final frame = Path()
      ..moveTo(0, size.height - 30)
      ..quadraticBezierTo(
        size.width * 0.28,
        size.height + 5,
        size.width * 0.5,
        size.height - 2,
      )
      ..quadraticBezierTo(
        size.width * 0.72,
        size.height + 5,
        size.width,
        size.height - 30,
      );
    final gold = Paint()
      ..color = const Color(0xFFE5C16E)
      ..style = PaintingStyle.stroke
      ..strokeWidth = 4
      ..strokeCap = StrokeCap.round;
    canvas.drawPath(frame, gold);

    final highlight = Paint()
      ..color = const Color(0xFFFFE7A4)
      ..style = PaintingStyle.stroke
      ..strokeWidth = 1.2;
    canvas.drawPath(frame.shift(const Offset(0, -4)), highlight);
  }

  @override
  bool shouldRepaint(covariant CustomPainter oldDelegate) => false;
}

class _HeaderOrnamentPainter extends CustomPainter {
  const _HeaderOrnamentPainter();

  @override
  void paint(Canvas canvas, Size size) {
    final line = Paint()
      ..color = const Color(0x66D8C18A)
      ..style = PaintingStyle.stroke
      ..strokeWidth = 1.15;

    void drawCorner(double cx, double cy, double direction) {
      canvas.save();
      canvas.translate(cx, cy);
      canvas.scale(direction, 1);
      for (var ring = 0; ring < 5; ring++) {
        final radius = 24.0 + ring * 13;
        canvas.drawCircle(Offset.zero, radius, line);
        final path = Path();
        for (var i = 0; i < 8; i++) {
          final angle = (i * 3.141592653589793 / 4);
          final point = Offset(
            radius * 0.72 * _cos(angle),
            radius * 0.72 * _sin(angle),
          );
          if (i == 0) {
            path.moveTo(point.dx, point.dy);
          } else {
            path.lineTo(point.dx, point.dy);
          }
        }
        path.close();
        canvas.drawPath(path, line);
      }
      canvas.restore();
    }

    drawCorner(5, 8, 1);
    drawCorner(size.width - 5, 8, -1);

    final centerGlow = Paint()
      ..shader = const RadialGradient(
        colors: [Color(0x332D80D8), Color(0x000D3D88)],
      ).createShader(
        Rect.fromCircle(
          center: Offset(0, 0),
          radius: size.width * 0.42,
        ).shift(Offset(size.width * 0.5, size.height * 0.25)),
      );
    canvas.drawRect(Offset.zero & size, centerGlow);
  }

  double _cos(double value) => _trig(value, true);
  double _sin(double value) => _trig(value, false);

  double _trig(double value, bool cosine) {
    return cosine ? _cosApprox(value) : _sinApprox(value);
  }

  double _cosApprox(double value) {
    // A compact polynomial approximation is sufficient for the ornament geometry.
    final x = value;
    return 1 - (x * x / 2) + (x * x * x * x / 24);
  }

  double _sinApprox(double value) {
    final x = value;
    return x - (x * x * x / 6) + (x * x * x * x * x / 120);
  }

  @override
  bool shouldRepaint(covariant CustomPainter oldDelegate) => false;
}

class _CategoryShortcuts extends StatelessWidget {
  const _CategoryShortcuts();

  static const List<(String, String)> items = [
    ('📖', 'قرآن کریم'),
    ('🙏', 'ادعیه'),
    ('📿', 'اذکار'),
    ('▦', 'مناسبت‌ها'),
    ('🕌', 'عبادات'),
  ];

  @override
  Widget build(BuildContext context) {
    return SizedBox(
      height: 76,
      child: ListView.separated(
        scrollDirection: Axis.horizontal,
        itemCount: items.length,
        padding: const EdgeInsets.symmetric(vertical: 16),
        separatorBuilder: (_, __) => const SizedBox(width: 10),
        itemBuilder: (context, index) {
          final item = items[index];
          final selected = index == 0;
          return Container(
            padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 8),
            decoration: BoxDecoration(
              gradient: LinearGradient(
                colors: selected
                    ? const [Color(0xFF1275F4), Color(0xFF0836D1)]
                    : const [Colors.white, Color(0xFFF0F6FF)],
              ),
              borderRadius: BorderRadius.circular(26),
              border: Border.all(color: const Color(0xFFD3E2FF)),
              boxShadow: const [
                BoxShadow(
                  color: Color(0x18000000),
                  blurRadius: 3,
                  offset: Offset(0, 2),
                ),
              ],
            ),
            child: Row(
              mainAxisSize: MainAxisSize.min,
              children: [
                Text(item.$1, style: TextStyle(fontSize: 19, color: selected ? Colors.white : const Color(0xFF0F5BC3))),
                const SizedBox(width: 5),
                Text(
                  item.$2,
                  style: TextStyle(
                    fontFamily: 'Sahel',
                    fontSize: 11,
                    fontWeight: FontWeight.w900,
                    color: selected ? Colors.white : const Color(0xFF082071),
                  ),
                ),
              ],
            ),
          );
        },
      ),
    );
  }
}

class _DailyVerseCard extends StatelessWidget {
  const _DailyVerseCard();

  @override
  Widget build(BuildContext context) {
    return Container(
      height: 220,
      padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 12),
      decoration: BoxDecoration(
        gradient: const LinearGradient(
          colors: [Color(0xFF041434), Color(0xFF051C43), Color(0xFF031331)],
        ),
        borderRadius: BorderRadius.circular(26),
        border: Border.all(color: const Color(0xFF4A6AA5)),
        boxShadow: const [
          BoxShadow(color: Color(0x22000000), blurRadius: 5, offset: Offset(0, 3)),
        ],
      ),
      child: const Column(
        mainAxisAlignment: MainAxisAlignment.center,
        children: [
          Text(
            '📖  آیه امروز',
            style: TextStyle(
              fontFamily: 'Sahel',
              fontSize: 18,
              fontWeight: FontWeight.w900,
              color: Color(0xFFFFCA5B),
            ),
          ),
          SizedBox(height: 18),
          Text(
            'در حال دریافت آیه امروز...',
            textAlign: TextAlign.center,
            maxLines: 2,
            style: TextStyle(fontFamily: 'Amiri', fontSize: 24, color: Colors.white),
          ),
        ],
      ),
    );
  }
}

class _AssistantBanner extends StatelessWidget {
  const _AssistantBanner();

  @override
  Widget build(BuildContext context) {
    return Container(
      height: 220,
      padding: const EdgeInsets.all(14),
      decoration: BoxDecoration(
        gradient: const LinearGradient(
          begin: Alignment.topLeft,
          end: Alignment.bottomRight,
          colors: [Color(0xFFE2F4FF), Color(0xFFF0F9FF), Color(0xFFD5EDFF)],
        ),
        borderRadius: BorderRadius.circular(25),
        border: Border.all(color: const Color(0xFFC6DAF6)),
        boxShadow: const [
          BoxShadow(color: Color(0x18000000), blurRadius: 4, offset: Offset(0, 2)),
        ],
      ),
      child: Row(
        children: [
          Expanded(
            flex: 2,
            child: Column(
              mainAxisAlignment: MainAxisAlignment.center,
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                const Text(
                  'دستیار هوشمند زادالمعاد',
                  style: TextStyle(fontSize: 20, fontWeight: FontWeight.w900, color: Color(0xFF082071)),
                ),
                const SizedBox(height: 8),
                const Text(
                  'برای ورود به فضای گفت‌وگو لمس کنید',
                  style: TextStyle(fontSize: 15, fontWeight: FontWeight.w900, color: Color(0xFF0D3D8F)),
                ),
                const SizedBox(height: 14),
                Container(
                  width: 58,
                  height: 58,
                  alignment: Alignment.center,
                  decoration: const BoxDecoration(color: Color(0xFF164FDC), shape: BoxShape.circle),
                  child: const Text('➜', style: TextStyle(color: Colors.white, fontSize: 27)),
                ),
              ],
            ),
          ),
          const Expanded(
            child: Align(
              alignment: Alignment.centerLeft,
              child: Text('🤖', style: TextStyle(fontSize: 76)),
            ),
          ),
        ],
      ),
    );
  }
}

class _BottomNavigation extends StatelessWidget {
  const _BottomNavigation();

  static const List<(String, String)> items = [
    ('⌂', 'خانه'),
    ('▦', 'تقویم'),
    ('ⓘ', 'درباره ما'),
    ('♙', 'کاربری'),
  ];

  @override
  Widget build(BuildContext context) {
    return Container(
      height: 84,
      padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 5),
      decoration: const BoxDecoration(
        color: Color(0xFFFAFBFF),
        borderRadius: BorderRadius.vertical(top: Radius.circular(24)),
        border: Border(top: BorderSide(color: Color(0xFFDFE7FF))),
        boxShadow: [BoxShadow(color: Color(0x1A000000), blurRadius: 12, offset: Offset(0, -3))],
      ),
      child: Row(
        children: List.generate(items.length, (index) {
          final item = items[index];
          final selected = index == 0;
          return Expanded(
            child: Container(
              margin: const EdgeInsets.symmetric(horizontal: 3),
              decoration: BoxDecoration(
                color: selected ? const Color(0xFFE6EEFF) : Colors.transparent,
                borderRadius: BorderRadius.circular(20),
              ),
              child: Column(
                mainAxisAlignment: MainAxisAlignment.center,
                children: [
                  Text(item.$1, style: TextStyle(fontSize: 25, color: selected ? const Color(0xFF183ED2) : const Color(0xFF3E4B8B))),
                  Text(item.$2, style: TextStyle(fontSize: 11, fontWeight: selected ? FontWeight.w900 : FontWeight.normal, color: selected ? const Color(0xFF183ED2) : const Color(0xFF3E4B8B))),
                ],
              ),
            ),
          );
        }),
      ),
    );
  }
}

void _showNotMigrated(BuildContext context, String feature) {
  ScaffoldMessenger.of(context).showSnackBar(
    SnackBar(content: Text('بخش «$feature» در مرحله بعد منتقل می‌شود.')),
  );
}
