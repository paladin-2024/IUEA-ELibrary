class AppStrings {
  AppStrings._();

  static const String appName       = 'Usomi';
  static const String tagline       = 'Your Gateway to Knowledge';

  /// Browse topics; each is a catalogue category.
  static const List<String> topics = [
    'Fiction', 'Science', 'History', 'Business', 'Philosophy',
    'Technology', 'Arts', 'Health', 'Law', 'Education',
  ];

  // Auth
  static const String login         = 'Sign In';
  static const String register      = 'Create Account';
  static const String logout        = 'Sign Out';
  static const String email         = 'Email address';
  static const String password      = 'Password';
  static const String fullName      = 'Full name';
  static const String forgotPw      = 'Forgot password?';
  static const String noAccount     = "Don't have an account?";
  static const String haveAccount   = 'Already have an account?';
  static const String signUp        = 'Sign Up';
  static const String signIn        = 'Sign In';

  // Home
  static const String home          = 'Home';
  static const String library       = 'My Library';
  static const String search        = 'Search';
  static const String podcasts      = 'Podcasts';
  static const String profile       = 'Profile';

  // Books
  static const String readNow       = 'Read Now';
  static const String listen        = 'Listen';
  static const String featured      = 'Featured Books';
  static const String recentlyAdded = 'Recently Added';
  static const String similarBooks  = 'Similar Books';
  static const String noBooks       = 'No books found';

  // Reader
  static const String aiAssistant   = 'AI Assistant';
  static const String askAboutBook  = 'Ask about this book…';
  static const String thinking      = 'Thinking…';

  // Errors
  static const String networkError  = 'Network error. Check your connection.';
  static const String genericError  = 'Something went wrong. Try again.';
  static const String loginRequired = 'Please sign in to continue.';
}
