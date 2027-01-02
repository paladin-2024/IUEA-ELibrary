import '../models/book_model.dart';
import '../services/api_service.dart';
import '../../core/constants/api_constants.dart';

class BookRepository {
  final ApiService _api;
  BookRepository(this._api);

  // ── getBooks ────────────────────────────────────────────────────────────────
  Future<List<BookModel>> getBooks({Map<String, dynamic>? filters}) async {
    final response = await _api.get(ApiConstants.books, params: filters);
    return (response.data['books'] as List<dynamic>)
        .map((b) => BookModel.fromJson(b as Map<String, dynamic>))
        .toList();
  }

  // ── getFeatured ─────────────────────────────────────────────────────────────
  Future<List<BookModel>> getFeatured() async {
    final response = await _api.get(ApiConstants.bookFeatured);
    return (response.data['books'] as List<dynamic>)
        .map((b) => BookModel.fromJson(b as Map<String, dynamic>))
        .toList();
  }

  // ── getContinueReading ──────────────────────────────────────────────────────
  Future<List<BookModel>> getContinueReading() async {
    final response = await _api.get(ApiConstants.bookContinue);
    return (response.data['books'] as List<dynamic>)
        .map((b) => BookModel.fromJson(b as Map<String, dynamic>))
        .toList();
  }

  // ── searchBooks ─────────────────────────────────────────────────────────────
  /// Catalogue hits plus outside books that can be opened here.
  Future<({List<BookModel> books, List<BookModel> external})> searchBooks(
    String query, {
    String? category,
    String? language,
  }) async {
    final response = await _api.get(ApiConstants.bookSearch, params: {
      'q': query,
      if (category != null) 'category': category,
      if (language != null) 'language': language,
    });
    List<BookModel> parse(String key) => (response.data[key] as List<dynamic>? ?? [])
        .map((b) => BookModel.fromJson(b as Map<String, dynamic>))
        .toList();
    return (
      books:    parse('books'),
      external: parse('external').where((b) => b.archiveId != null || b.hasFile).toList(),
    );
  }

  // ── resolve ─────────────────────────────────────────────────────────────────
  /// Adds an outside book to the catalogue so progress, saves and reviews work on it.
  Future<BookModel> resolve(BookModel b) async {
    final gutenberg = b.archiveId == null ? RegExp(r'^g(\d+)$').firstMatch(b.id)?.group(1) : null;
    final response = await _api.post(ApiConstants.bookResolve, data: {
      'title': b.title, 'author': b.author, 'category': b.category,
      'coverUrl': b.coverUrl, 'description': b.description,
      if (b.archiveId != null) ...{'archiveId': b.archiveId, 'source': 'archive'},
      if (gutenberg != null) ...{'gutenbergId': int.parse(gutenberg), 'source': 'gutenberg'},
      if (b.hasFile) ...{'fileUrl': b.fileUrl, 'fileFormat': b.fileFormat},
    });
    return BookModel.fromJson(response.data['book'] as Map<String, dynamic>);
  }

  // ── saved ───────────────────────────────────────────────────────────────────
  Future<void> setSaved(String id, bool saved) => saved
      ? _api.post(ApiConstants.librarySave(id))
      : _api.delete(ApiConstants.librarySave(id));

  // ── getBookById ─────────────────────────────────────────────────────────────
  Future<BookModel> getBookById(String id) async {
    final response = await _api.get(ApiConstants.bookDetail(id));
    return BookModel.fromJson(response.data['book'] as Map<String, dynamic>);
  }

  // ── getSimilar ──────────────────────────────────────────────────────────────
  Future<List<BookModel>> getSimilar(String id) async {
    final response = await _api.get(ApiConstants.bookSimilar(id));
    return (response.data['books'] as List<dynamic>)
        .map((b) => BookModel.fromJson(b as Map<String, dynamic>))
        .toList();
  }

  // ── getBooksByAuthor ────────────────────────────────────────────────────────
  Future<List<BookModel>> getBooksByAuthor(String authorName) async {
    // /books ignores q; search matches titles too, so keep only this author's.
    final response = await _api.get(ApiConstants.bookSearch,
        params: {'q': authorName, 'limit': 40});
    return (response.data['books'] as List<dynamic>)
        .map((b) => BookModel.fromJson(b as Map<String, dynamic>))
        .where((b) => b.author.toLowerCase().contains(authorName.toLowerCase()))
        .toList();
  }
}
