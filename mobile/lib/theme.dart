import 'package:flutter/material.dart';

/// Même identité que le Web : encre bleu nuit, jaune signal, angles droits, police Barlow.
const ink = Color(0xFF14213D);
const signal = Color(0xFFFFCC00);
const condensed = 'BarlowSemiCondensed';
const _square = RoundedRectangleBorder(borderRadius: BorderRadius.all(Radius.circular(2)));

ThemeData appTheme(Brightness brightness) {
  final dark = brightness == Brightness.dark;
  final surface = dark ? const Color(0xFF131A2A) : const Color(0xFFE9ECEA);
  final accent = dark ? const Color(0xFF5B78F0) : const Color(0xFF1F3FD1);
  return ThemeData(
    fontFamily: 'Barlow',
    colorScheme: ColorScheme.fromSeed(seedColor: accent, brightness: brightness)
        .copyWith(primary: accent, onPrimary: Colors.white, surface: surface),
    scaffoldBackgroundColor: surface,
    appBarTheme: const AppBarTheme(
      backgroundColor: ink,
      foregroundColor: Colors.white,
      shape: Border(bottom: BorderSide(color: signal, width: 4)),
      titleTextStyle: TextStyle(fontFamily: condensed, fontSize: 24, fontWeight: FontWeight.w600, color: Colors.white),
    ),
    navigationBarTheme: NavigationBarThemeData(
      backgroundColor: ink,
      indicatorColor: signal,
      indicatorShape: _square,
      iconTheme: WidgetStateProperty.resolveWith(
        (states) => IconThemeData(color: states.contains(WidgetState.selected) ? ink : Colors.white70),
      ),
      labelTextStyle: const WidgetStatePropertyAll(TextStyle(fontFamily: 'Barlow', color: Colors.white)),
    ),
    inputDecorationTheme: InputDecorationTheme(
      filled: true,
      fillColor: dark ? const Color(0xFF1B2438) : Colors.white,
      border: const OutlineInputBorder(borderRadius: BorderRadius.all(Radius.circular(2))),
    ),
    filledButtonTheme: const FilledButtonThemeData(style: ButtonStyle(shape: WidgetStatePropertyAll(_square))),
  );
}

/// Section à trait épais, comme sur le Web.
class Panel extends StatelessWidget {
  const Panel({super.key, required this.child});

  final Widget child;

  @override
  Widget build(BuildContext context) {
    final dark = Theme.of(context).brightness == Brightness.dark;
    return Container(
      margin: const EdgeInsets.only(bottom: 10),
      decoration: BoxDecoration(
        color: dark ? const Color(0xFF1B2438) : Colors.white,
        border: Border(top: BorderSide(color: dark ? Colors.white54 : ink, width: 3)),
      ),
      child: Material(type: MaterialType.transparency, child: child),
    );
  }
}

/// Compteur à rouleaux : le dernier chiffre rouge est la décimale.
class Meter extends StatelessWidget {
  const Meter({super.key, required this.value});

  final num value;

  @override
  Widget build(BuildContext context) {
    final digits = (value * 10).round().toString().padLeft(7, '0').split('');
    return Semantics(
      label: '${value.toStringAsFixed(1)} kWh',
      excludeSemantics: true,
      child: FittedBox(
        fit: BoxFit.scaleDown,
        child: Container(
          color: const Color(0xFF0A0F1C),
          padding: const EdgeInsets.all(6),
          child: Row(mainAxisSize: MainAxisSize.min, children: [
            for (var i = 0; i < digits.length; i++)
              Container(
                width: 32,
                margin: const EdgeInsets.only(right: 3),
                alignment: Alignment.center,
                color: i == digits.length - 1 ? const Color(0xFFA81E15) : const Color(0xFF2B3349),
                child: Text(
                  digits[i],
                  textScaler: TextScaler.noScaling,
                  style: const TextStyle(fontFamily: condensed, fontSize: 40, fontWeight: FontWeight.w600, color: Colors.white),
                ),
              ),
            const Padding(
              padding: EdgeInsets.symmetric(horizontal: 6),
              child: Text('kWh', textScaler: TextScaler.noScaling, style: TextStyle(color: signal)),
            ),
          ]),
        ),
      ),
    );
  }
}

/// Limite la largeur sur tablette, Windows et Web.
class Content extends StatelessWidget {
  const Content({super.key, required this.child});

  final Widget child;

  @override
  Widget build(BuildContext context) => Center(
        child: ConstrainedBox(constraints: const BoxConstraints(maxWidth: 560), child: child),
      );
}

class BusyButton extends StatelessWidget {
  const BusyButton({super.key, required this.busy, required this.label, required this.onPressed});

  final bool busy;
  final String label;
  final VoidCallback onPressed;

  @override
  Widget build(BuildContext context) => FilledButton(
        style: FilledButton.styleFrom(minimumSize: const Size.fromHeight(52)),
        onPressed: busy ? null : onPressed,
        child: busy
            ? const SizedBox.square(dimension: 22, child: CircularProgressIndicator(strokeWidth: 2.5))
            : Text(label),
      );
}
