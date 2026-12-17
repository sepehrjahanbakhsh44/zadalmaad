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
    return Container(
      height: 173,
      padding: const EdgeInsets.fromLTRB(16, 8, 16, 14),
      decoration: const BoxDecoration(
        gradient: LinearGradient(
          begin: Alignment.topLeft,
          end: Alignment.bottomRight,
          colors: [Color(0xFF051C70), Color(0xFF0841BE), Color(0xFF1068DD)],
        ),
        borderRadius: BorderRadius.only(
          bottomLeft: Radius.circular(72),
          bottomRight: Radius.circular(72),
        ),
      ),
      child: Column(
        children: [
          SizedBox(
            height: 106,
            child: Stack(
              alignment: Alignment.center,
              children: [
                const Column(
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    Text(
                      'زادالمعاد',
                      style: TextStyle(
                        fontFamily: 'Lalezar',
                        fontSize: 29,
                        height: 1.35,
                        color: Colors.white,
                      ),
                    ),
                    Text(
                      'همراه معنوی زندگی',
                      style: TextStyle(
                        fontFamily: 'Sahel',
                        fontSize: 14,
                        fontWeight: FontWeight.w900,
                        color: Color(0xFFECF5FF),
                      ),
                    ),
                  ],
                ),
                Align(
                  alignment: Alignment.centerRight,
                  child: _HeaderAction(
                    symbol: '◎',
                    description: 'تنظیمات و زبان',
                    onTap: () => _showNotMigrated(context, 'تنظیمات و زبان'),
                  ),
                ),
                Align(
                  alignment: Alignment.centerLeft,
                  child: _HeaderAction(
                    symbol: '⌕',
                    description: 'جستجو',
                    onTap: () => _showNotMigrated(context, 'جستجو'),
                  ),
                ),
              ],
            ),
          ),
        ],
      ),
    );
  }
}

class _HeaderAction extends StatelessWidget {
  const _HeaderAction({
    required this.symbol,
    required this.description,
    required this.onTap,
  });

  final String symbol;
  final String description;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    return Semantics(
      button: true,
      label: description,
      child: InkWell(
        onTap: onTap,
        borderRadius: BorderRadius.circular(40),
        child: Container(
          width: 42,
          height: 42,
          alignment: Alignment.center,
          decoration: BoxDecoration(
            color: const Color(0x23FFFFFF),
            shape: BoxShape.circle,
            border: Border.all(color: const Color(0x78A0CDFF)),
          ),
          child: Text(
            symbol,
            style: const TextStyle(
              color: Colors.white,
              fontSize: 25,
              height: 1,
            ),
          ),
        ),
      ),
    );
  }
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
                    color: selected ? Colors.white : navy,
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
          const Expanded(
            child: Align(
              alignment: Alignment.centerRight,
              child: Text('🤖', style: TextStyle(fontSize: 76)),
            ),
          ),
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
