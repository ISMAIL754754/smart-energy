import 'package:flutter/material.dart';

// Émulateur Android : 10.0.2.2 désigne la machine hôte.
const apiUrl = 'http://10.0.2.2:8080/api';

void main() => runApp(const MaterialApp(
      title: 'Smart Energy',
      home: Scaffold(body: Center(child: Text('Smart Energy'))),
    ));
