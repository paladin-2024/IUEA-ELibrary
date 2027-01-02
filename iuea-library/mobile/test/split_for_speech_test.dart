import 'package:flutter_test/flutter_test.dart';
import 'package:iuea_library/presentation/reader/audio_player_screen.dart';

void main() {
  test('parts end on sentences and lose nothing', () {
    final text  = List.generate(12, (i) => 'Sentence number $i is about this long.').join(' ');
    final parts = splitForSpeech(text, size: 100);
    expect(parts.length, greaterThan(3));
    expect(parts.every((p) => p.endsWith('.')), isTrue);
    expect(parts.join(' '), text);
  });

  test('one long sentence and empty text still give one part', () {
    expect(splitForSpeech('word ' * 200), hasLength(1));
    expect(splitForSpeech(''), ['']);
  });
}
