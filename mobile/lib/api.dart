import 'dart:convert';

import 'package:http/http.dart' as http;

// Émulateur Android : 10.0.2.2 désigne la machine hôte.
// Téléphone réel : flutter run --dart-define=API_URL=http://<IP du PC>:8081/api
const apiUrl = String.fromEnvironment('API_URL', defaultValue: 'http://10.0.2.2:8081/api');

class ApiError implements Exception {
  ApiError(this.message, this.status);
  final String message;
  final int status;

  @override
  String toString() => message;
}

/// Jeton gardé en mémoire : il faut se reconnecter après la fermeture de l'application.
String? token;

Future<dynamic> api(String path, {Map<String, Object?>? body}) async {
  final uri = Uri.parse('$apiUrl$path');
  final headers = <String, String>{
    if (body != null) 'Content-Type': 'application/json',
    if (token != null) 'Authorization': 'Bearer $token',
  };
  final http.Response response;
  try {
    final request = body == null
        ? http.get(uri, headers: headers)
        : http.post(uri, headers: headers, body: jsonEncode(body));
    response = await request.timeout(const Duration(seconds: 15));
  } catch (_) {
    throw ApiError('Serveur injoignable', 0);
  }
  dynamic data;
  try {
    data = jsonDecode(utf8.decode(response.bodyBytes));
  } on FormatException {
    data = null;
  }
  if (response.statusCode >= 400) {
    final message = data is Map ? data['message'] : null;
    throw ApiError('${message ?? 'Erreur ${response.statusCode}'}', response.statusCode);
  }
  return data;
}
