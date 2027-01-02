import 'dart:io';
import 'package:flutter_test/flutter_test.dart';
import 'package:iuea_library/core/constants/app_art.dart';

void main() {
  test('every illustration is bundled', () {
    for (final a in Art.values) {
      expect(File(a.asset).existsSync(), isTrue, reason: a.asset);
    }
  });

  test('topics pick the specific match before the general one', () {
    expect(Art.forTopic('Law').art, Art.shield);
    expect(Art.forTopic('Fiction').art, Art.notebook);
    expect(Art.forTopic('Health Sciences').art, Art.heart);
    expect(Art.forTopic('Computer Science').art, Art.computer);
    expect(Art.forTopic('Science').art, Art.lab);
    expect(Art.forTopic('Arts').art, Art.palette);
    expect(Art.forTopic('Something else').art, Art.explorer);
  });
}
