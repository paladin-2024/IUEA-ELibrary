import 'package:flutter_test/flutter_test.dart';
import 'package:iuea_library/data/models/progress_model.dart';

void main() {
  test('reads the API shape: bookId string plus an embedded book', () {
    final p = ProgressModel.fromJson({
      'id': 'p1', 'userId': 'u1', 'bookId': 'b1', 'percentComplete': 40,
      'book': {'id': 'b1', 'title': 'Torts', 'author': 'Mugisha'},
    });
    expect(p.bookId, 'b1');
    expect(p.book?.title, 'Torts');
  });
}
