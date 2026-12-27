import 'package:flutter/material.dart';

import 'api.dart';
import 'main.dart';
import 'theme.dart';

void logout(BuildContext context) {
  token = null;
  Navigator.of(context).pushReplacement(MaterialPageRoute(builder: (_) => const LoginScreen()));
}

class HomeScreen extends StatefulWidget {
  const HomeScreen({super.key});

  @override
  State<HomeScreen> createState() => _HomeScreenState();
}

class _HomeScreenState extends State<HomeScreen> {
  int _index = 0;

  @override
  Widget build(BuildContext context) {
    const pages = <Widget>[EntryScreen(), HistoryScreen(), StatsScreen()];
    return Scaffold(
      appBar: AppBar(
        title: const Text('Smart Energy'),
        actions: [
          IconButton(tooltip: 'Déconnexion', icon: const Icon(Icons.logout), onPressed: () => logout(context)),
        ],
      ),
      body: SafeArea(child: Content(child: pages[_index])),
      bottomNavigationBar: NavigationBar(
        selectedIndex: _index,
        onDestinationSelected: (i) => setState(() => _index = i),
        destinations: const [
          NavigationDestination(icon: Icon(Icons.add_circle_outline), label: 'Saisie'),
          NavigationDestination(icon: Icon(Icons.history), label: 'Historique'),
          NavigationDestination(icon: Icon(Icons.bar_chart), label: 'Statistiques'),
        ],
      ),
    );
  }
}

/// Charge des données puis construit l'écran ; propose de réessayer en cas d'erreur.
class Loader<T> extends StatefulWidget {
  const Loader({super.key, required this.load, required this.builder});

  final Future<T> Function() load;
  final Widget Function(BuildContext context, T data) builder;

  @override
  State<Loader<T>> createState() => _LoaderState<T>();
}

class _LoaderState<T> extends State<Loader<T>> {
  late Future<T> _future = widget.load();

  @override
  Widget build(BuildContext context) {
    return FutureBuilder<T>(
      future: _future,
      builder: (context, snapshot) {
        if (snapshot.connectionState != ConnectionState.done) {
          return const Center(child: CircularProgressIndicator());
        }
        final error = snapshot.error;
        if (error != null) {
          final expired = error is ApiError && error.status == 401;
          return Center(
            child: Column(mainAxisSize: MainAxisSize.min, children: [
              Text(expired ? 'Session expirée' : '$error'),
              TextButton(
                onPressed: expired
                    ? () => logout(context)
                    : () => setState(() {
                          _future = widget.load();
                        }),
                child: Text(expired ? 'Se reconnecter' : 'Réessayer'),
              ),
            ]),
          );
        }
        return widget.builder(context, snapshot.data as T);
      },
    );
  }
}

/// 12345.6 devient « 12 346 » ; les petites valeurs gardent une décimale.
String number(Object? value) {
  if (value is! num) return '$value';
  final fixed = value.abs() >= 1000 || value % 1 == 0 ? value.toStringAsFixed(0) : value.toStringAsFixed(1);
  return fixed.replaceAllMapped(RegExp(r'(\d)(?=(\d{3})+(\.|$))'), (m) => '${m[1]} ');
}

String day(DateTime d) => d.toIso8601String().substring(0, 10);

class EntryScreen extends StatelessWidget {
  const EntryScreen({super.key});

  @override
  Widget build(BuildContext context) {
    return Loader<List<dynamic>>(
      load: () async => await api('/buildings') as List<dynamic>,
      builder: (context, buildings) => buildings.isEmpty
          ? const Center(child: Text('Aucun bâtiment ne vous est attribué.'))
          : EntryForm(buildings: buildings),
    );
  }
}

class EntryForm extends StatefulWidget {
  const EntryForm({super.key, required this.buildings});

  final List<dynamic> buildings;

  @override
  State<EntryForm> createState() => _EntryFormState();
}

class _EntryFormState extends State<EntryForm> {
  final _form = GlobalKey<FormState>();
  final _kwh = TextEditingController();
  int? _building;
  DateTime _date = DateTime.now();
  bool _busy = false;

  @override
  void dispose() {
    _kwh.dispose();
    super.dispose();
  }

  double? _parse(String? text) => double.tryParse((text ?? '').trim().replaceAll(',', '.'));

  Future<void> _pickDate() async {
    final picked = await showDatePicker(
      context: context,
      initialDate: _date,
      firstDate: DateTime(2020),
      lastDate: DateTime.now(),
    );
    if (picked != null && mounted) setState(() => _date = picked);
  }

  Future<void> _save() async {
    if (!_form.currentState!.validate()) return;
    setState(() => _busy = true);
    String message;
    try {
      await api('/readings', body: {'buildingId': _building, 'date': day(_date), 'kwh': _parse(_kwh.text)});
      message = 'Relevé enregistré';
      _kwh.clear();
    } on ApiError catch (e) {
      message = e.message;
    }
    if (!mounted) return;
    setState(() => _busy = false);
    ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(message)));
  }

  @override
  Widget build(BuildContext context) {
    return Form(
      key: _form,
      child: ListView(
        padding: const EdgeInsets.all(20),
        children: [
          Text('Nouveau relevé', style: Theme.of(context).textTheme.headlineSmall),
          const SizedBox(height: 16),
          DropdownButtonFormField<int>(
            initialValue: _building,
            isExpanded: true,
            decoration: const InputDecoration(labelText: 'Bâtiment', prefixIcon: Icon(Icons.apartment)),
            items: [
              for (final b in widget.buildings)
                DropdownMenuItem<int>(value: b['id'] as int, child: Text(b['nom'] as String)),
            ],
            onChanged: (value) => _building = value,
            validator: (value) => value == null ? 'Choisissez un bâtiment' : null,
          ),
          const SizedBox(height: 12),
          InkWell(
            onTap: _pickDate,
            child: InputDecorator(
              decoration: const InputDecoration(labelText: 'Date', prefixIcon: Icon(Icons.calendar_today)),
              child: Text(day(_date)),
            ),
          ),
          const SizedBox(height: 12),
          TextFormField(
            controller: _kwh,
            keyboardType: const TextInputType.numberWithOptions(decimal: true),
            decoration: const InputDecoration(
              labelText: 'Consommation',
              suffixText: 'kWh',
              prefixIcon: Icon(Icons.bolt),
            ),
            validator: (value) {
              final kwh = _parse(value);
              return kwh == null || !kwh.isFinite || kwh < 0 ? 'Valeur positive attendue' : null;
            },
          ),
          const SizedBox(height: 24),
          BusyButton(busy: _busy, label: 'Enregistrer', onPressed: _save),
        ],
      ),
    );
  }
}

class HistoryScreen extends StatelessWidget {
  const HistoryScreen({super.key});

  Future<(List<dynamic>, Map<int, String>)> _load() async {
    final buildings = await api('/buildings') as List<dynamic>;
    final readings = await api('/readings') as List<dynamic>;
    final names = {for (final b in buildings) b['id'] as int: b['nom'] as String};
    return (readings.reversed.toList(), names);
  }

  @override
  Widget build(BuildContext context) {
    return Loader<(List<dynamic>, Map<int, String>)>(
      load: _load,
      builder: (context, data) {
        final (readings, names) = data;
        if (readings.isEmpty) return const Center(child: Text('Aucun relevé.'));
        return ListView.builder(
          padding: const EdgeInsets.all(12),
          itemCount: readings.length,
          itemBuilder: (context, i) {
            final r = readings[i];
            return Panel(
              child: ListTile(
                title: Text(names[r['buildingId']] ?? 'Bâtiment ${r['buildingId']}'),
                subtitle: Text(r['date'] as String),
                trailing: Text('${number(r['kwh'])} kWh',
                    style: const TextStyle(fontFamily: condensed, fontSize: 22, fontWeight: FontWeight.w600)),
              ),
            );
          },
        );
      },
    );
  }
}

class StatsScreen extends StatelessWidget {
  const StatsScreen({super.key});

  Future<(Map<String, dynamic>, List<dynamic>)> _load() async {
    final kpis = await api('/analytics/kpis') as Map<String, dynamic>;
    final buildings = await api('/analytics/buildings') as List<dynamic>;
    return (kpis, buildings);
  }

  @override
  Widget build(BuildContext context) {
    return Loader<(Map<String, dynamic>, List<dynamic>)>(
      load: _load,
      builder: (context, data) {
        final (kpis, buildings) = data;
        final text = Theme.of(context).textTheme;
        final top = buildings.isEmpty ? 0.0 : (buildings.first['total'] as num).toDouble();

        Widget tile(String label, Object? value, String unit) => Panel(
              child: ListTile(
                title: Text(label),
                trailing: Text(value == null ? '—' : '${number(value)} $unit', style: text.titleMedium),
              ),
            );

        return ListView(
          padding: const EdgeInsets.all(12),
          children: [
            Panel(
              child: Padding(
                padding: const EdgeInsets.all(16),
                child: Column(children: [
                  Text('Consommation totale', style: text.titleMedium),
                  const SizedBox(height: 10),
                  Meter(value: kpis['total'] as num),
                ]),
              ),
            ),
            tile('Moyenne par jour', kpis['moyenneJour'], 'kWh'),
            tile('Pic journalier', kpis['pic'], 'kWh'),
            tile('Variation mensuelle', kpis['variationMois'], '%'),
            tile('Anomalies détectées', kpis['nbAnomalies'], ''),
            if (buildings.isNotEmpty)
              Padding(
                padding: const EdgeInsets.fromLTRB(4, 20, 4, 8),
                child: Text('Total par bâtiment', style: text.titleLarge),
              ),
            // La liste est déjà triée par total décroissant : le premier sert d'échelle.
            for (final b in buildings)
              Padding(
                padding: const EdgeInsets.symmetric(horizontal: 4, vertical: 8),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.stretch,
                  children: [
                    Row(children: [
                      Expanded(child: Text(b['nom'] as String)),
                      Text('${number(b['total'])} kWh'),
                    ]),
                    const SizedBox(height: 4),
                    LinearProgressIndicator(
                      value: top > 0 ? (b['total'] as num) / top : 0,
                      minHeight: 8,
                    ),
                  ],
                ),
              ),
          ],
        );
      },
    );
  }
}
