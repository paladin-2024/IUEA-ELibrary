import 'package:flutter/material.dart';
import 'package:hugeicons/hugeicons.dart';

/// Interface icons: Hugeicons (stroke rounded; the free set has no filled style, so "on"
/// states for star, heart and bookmark use Material's rounded fills).
/// For illustration use `Art` (3dicons).
abstract class AppIcons {
  // ── Navigation ──────────────────────────────────────────────────────────
  static const IconData home            = HugeIcons.strokeRoundedHome03;
  static const IconData arrowBack       = HugeIcons.strokeRoundedArrowLeft02;
  static const IconData arrowForward    = HugeIcons.strokeRoundedArrowRight02;
  static const IconData chevronRight    = HugeIcons.strokeRoundedArrowRight01;
  static const IconData chevronDown     = HugeIcons.strokeRoundedArrowDown01;
  static const IconData chevronUp       = HugeIcons.strokeRoundedArrowUp01;
  static const IconData moreVert        = HugeIcons.strokeRoundedMoreVertical;
  static const IconData close           = HugeIcons.strokeRoundedCancel01;

  // ── Books & Reading ──────────────────────────────────────────────────────
  static const IconData book            = HugeIcons.strokeRoundedBook02;
  static const IconData bookpen         = HugeIcons.strokeRoundedBookOpen01;
  static const IconData bookark         = HugeIcons.strokeRoundedBookmark02;
  static const IconData bookarkFilled   = Icons.bookmark_rounded;
  // ignore: constant_identifier_names
  static const IconData bookark_added_outlined = HugeIcons.strokeRoundedBookmarkAdd02;
  static const IconData library         = HugeIcons.strokeRoundedBooks02;
  static const IconData pdf             = HugeIcons.strokeRoundedPdf01;
  static const IconData textSize        = HugeIcons.strokeRoundedTextFont;

  // ── Audio / Podcasts ─────────────────────────────────────────────────────
  static const IconData podcasts        = HugeIcons.strokeRoundedPodcast;
  static const IconData headphones      = HugeIcons.strokeRoundedHeadphones;
  static const IconData play            = HugeIcons.strokeRoundedPlay;
  static const IconData pause           = HugeIcons.strokeRoundedPause;
  static const IconData rewind          = HugeIcons.strokeRoundedBackward01;
  static const IconData back15          = HugeIcons.strokeRoundedGoBackward15Sec;
  static const IconData forward30       = HugeIcons.strokeRoundedGoForward30Sec;
  static const IconData skipForward     = HugeIcons.strokeRoundedForward01;
  static const IconData volume          = HugeIcons.strokeRoundedVolumeHigh;
  static const IconData stop            = HugeIcons.strokeRoundedStop;
  static const IconData mic             = HugeIcons.strokeRoundedMic01;

  // ── User / Profile ───────────────────────────────────────────────────────
  static const IconData person          = HugeIcons.strokeRoundedUser;
  static const IconData personOutline   = HugeIcons.strokeRoundedUserCircle;
  static const IconData school          = HugeIcons.strokeRoundedMortarboard02;
  static const IconData email           = HugeIcons.strokeRoundedMail01;
  static const IconData lock            = HugeIcons.strokeRoundedSquareLock02;
  static const IconData eyeOn           = HugeIcons.strokeRoundedView;
  static const IconData eyeOff          = HugeIcons.strokeRoundedViewOffSlash;
  static const IconData logout          = HugeIcons.strokeRoundedLogout03;
  static const IconData settings        = HugeIcons.strokeRoundedSettings01;
  static const IconData supportAgent    = HugeIcons.strokeRoundedCustomerService01;
  static const IconData phone           = HugeIcons.strokeRoundedCall;
  static const IconData palette         = HugeIcons.strokeRoundedPaintBoard;

  // ── Search & Discovery ───────────────────────────────────────────────────
  static const IconData search          = HugeIcons.strokeRoundedSearch01;
  static const IconData searchOff       = HugeIcons.strokeRoundedSearchRemove;

  // ── Actions ──────────────────────────────────────────────────────────────
  static const IconData download        = HugeIcons.strokeRoundedDownload04;
  static const IconData downloadDone    = HugeIcons.strokeRoundedCloudDownload;
  static const IconData share           = HugeIcons.strokeRoundedShare08;
  static const IconData quote           = HugeIcons.strokeRoundedQuoteDown;
  static const IconData copy            = HugeIcons.strokeRoundedCopy01;
  static const IconData edit            = HugeIcons.strokeRoundedPencilEdit02;
  static const IconData delete          = HugeIcons.strokeRoundedDelete02;
  static const IconData send            = HugeIcons.strokeRoundedSent;
  static const IconData refresh         = HugeIcons.strokeRoundedRefresh;
  static const IconData translate       = HugeIcons.strokeRoundedTranslate;
  static const IconData tune            = HugeIcons.strokeRoundedFilterHorizontal;
  static const IconData spellCheck      = HugeIcons.strokeRoundedTextCheck;
  static const IconData thumbUp         = HugeIcons.strokeRoundedThumbsUp;

  // ── Feedback & Status ────────────────────────────────────────────────────
  static const IconData check           = HugeIcons.strokeRoundedTick02;
  static const IconData checkCircle     = HugeIcons.strokeRoundedCheckmarkCircle02;
  static const IconData error           = HugeIcons.strokeRoundedAlertCircle;
  static const IconData warning         = HugeIcons.strokeRoundedAlert02;
  static const IconData info            = HugeIcons.strokeRoundedInformationCircle;
  static const IconData cloudOff        = HugeIcons.strokeRoundedWifiDisconnected01;

  // ── Notifications ────────────────────────────────────────────────────────
  static const IconData notification       = HugeIcons.strokeRoundedNotification03;
  static const IconData notificationOff    = HugeIcons.strokeRoundedNotificationOff03;
  static const IconData notificationActive = HugeIcons.strokeRoundedNotificationBubble;

  // ── UI Layout ────────────────────────────────────────────────────────────
  static const IconData grid            = HugeIcons.strokeRoundedGridView;
  static const IconData list            = HugeIcons.strokeRoundedLeftToRightListBullet;
  static const IconData viewList        = HugeIcons.strokeRoundedListView;
  static const IconData calendar        = HugeIcons.strokeRoundedCalendar03;
  static const IconData clock           = HugeIcons.strokeRoundedClock01;
  static const IconData location        = HugeIcons.strokeRoundedLocation01;
  static const IconData language        = HugeIcons.strokeRoundedGlobe02;

  // ── Misc ─────────────────────────────────────────────────────────────────
  static const IconData heart           = Icons.favorite_rounded;
  static const IconData heartOutline    = HugeIcons.strokeRoundedFavourite;
  static const IconData star            = Icons.star_rounded;
  static const IconData starOutline     = HugeIcons.strokeRoundedStar;
  static const IconData fire            = HugeIcons.strokeRoundedFire;
  static const IconData aiSparkle       = HugeIcons.strokeRoundedSparkles;
  static const IconData bot             = HugeIcons.strokeRoundedAiChat02;
  static const IconData lightMode       = HugeIcons.strokeRoundedSun03;
  static const IconData darkMode        = HugeIcons.strokeRoundedMoon02;
}
