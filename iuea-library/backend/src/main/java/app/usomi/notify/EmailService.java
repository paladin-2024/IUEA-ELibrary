package app.usomi.notify;

import app.usomi.borrow.BorrowRequest;
import app.usomi.book.Book;
import app.usomi.config.AppProperties;
import app.usomi.user.User;
import jakarta.mail.internet.InternetAddress;
import java.time.Instant;
import java.time.Year;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

/**
 * Port of email.service.js, rebranded as Usomi. Every send is async and never throws into the
 * caller (the Express code fired these with .catch(console.error)). User-supplied text is escaped.
 */
@Service
public class EmailService {
  private static final Logger log = LoggerFactory.getLogger(EmailService.class);
  private static final String INK = "#14112B";
  private static final String ORANGE = "#FF6A3D";
  private static final String GOLD = "#FFC145";
  private static final String PAPER = "#FFF8EE";

  private final JavaMailSender mail;
  private final AppProperties props;

  public EmailService(JavaMailSender mail, AppProperties props) {
    this.mail = mail;
    this.props = props;
  }

  @Async
  public void sendOtp(User user, String otp, String purpose) {
    boolean reset = "reset".equals(purpose);
    String heading = reset ? "Password reset code" : "Verify your email";
    String subline = reset ? "Use this code to reset your password." : "Enter this code in the app to activate your account.";
    send(user.email,
        reset ? "Your Usomi password reset code" : "Your Usomi verification code",
        "<h2>" + heading + "</h2><p>Hi " + e(user.name) + ",</p><p>" + subline + "</p>"
            + "<div class=\"otp-box\"><div class=\"otp-code\">" + e(otp) + "</div>"
            + "<div class=\"otp-note\">Expires in 10 minutes · Do not share this code</div></div>"
            + "<p class=\"muted\">If you didn't request this, you can safely ignore this email.</p>",
        "Your Usomi " + (reset ? "password reset" : "verification") + " code is: " + otp
            + "\n\nExpires in 10 minutes. Do not share this code.");
  }

  @Async
  public void sendWelcome(User user) {
    send(user.email, "Welcome to Usomi!",
        "<h2>Karibu, " + e(user.name) + "!</h2><p>Your Usomi account is verified and ready.</p>"
            + "<p>Thousands of books, podcasts and an AI reading companion, all in one place.</p>"
            + cta("Start reading", props.webUrl())
            + "<p class=\"muted\">Happy reading!<br/>The Usomi team</p>",
        "Welcome to Usomi, " + user.name + "! Your account is ready.");
  }

  @Async
  public void sendWeeklyDigest(User user, int booksRead, int minutesRead, int sessions, String topBook) {
    String time = minutesRead >= 60 ? (minutesRead / 60) + "h " + (minutesRead % 60) + "m" : minutesRead + "m";
    send(user.email, "Your Usomi week in reading",
        "<h2>Your week in reading</h2><p>Hi " + e(user.name) + ", here's what you accomplished this week:</p>"
            + "<table class=\"stats\"><tr>" + stat(String.valueOf(booksRead), "Books completed")
            + stat(time, "Time reading") + stat(String.valueOf(sessions), "Sessions") + "</tr></table>"
            + (topBook != null ? "<p>You spent the most time with <strong>" + e(topBook) + "</strong>.</p>" : "")
            + cta("Keep reading", props.webUrl()),
        "Usomi weekly summary for " + user.name + ": " + booksRead + " books, " + time + " reading time.");
  }

  @Async
  public void sendBorrowRequestNotification(User student, Book book) {
    if (props.adminEmail() == null || props.adminEmail().isBlank()) return;
    send(props.adminEmail(), "New borrow request: " + book.title,
        "<h2>New borrow request</h2><p><strong>" + e(student.name) + "</strong> (" + e(student.email)
            + ") has requested to borrow:</p><p class=\"title\">" + e(book.title) + "</p>"
            + "<p class=\"muted\">by " + e(book.author) + "</p>"
            + cta("Review request", props.webUrl() + "/admin/loans"),
        student.name + " requested to borrow \"" + book.title + "\".");
  }

  @Async
  public void sendBorrowApproved(User student, BorrowRequest loan, Instant dueDate, String shelf, String notes) {
    String due = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH)
        .withZone(ZoneId.of("Africa/Kampala")).format(dueDate);
    send(student.email, "Borrow request approved: " + loan.bookTitle,
        "<h2>Your request was approved!</h2><p>Your request to borrow <strong>" + e(loan.bookTitle)
            + "</strong> has been approved.</p>"
            + (shelf != null ? "<p><strong>Pickup location:</strong> " + e(shelf) + "</p>" : "")
            + "<p><strong>Due date:</strong> " + due + "</p>"
            + (notes != null ? "<p><strong>Note from the library:</strong> " + e(notes) + "</p>" : "")
            + "<p>Please pick up the book within 3 days or the reservation may be cancelled.</p>",
        "Your borrow request for \"" + loan.bookTitle + "\" was approved. Due: " + due + ".");
  }

  @Async
  public void sendBorrowRejected(User student, BorrowRequest loan, String notes) {
    send(student.email, "Borrow request update: " + loan.bookTitle,
        "<h2>Request not approved</h2><p>Your request to borrow <strong>" + e(loan.bookTitle)
            + "</strong> could not be approved at this time.</p>"
            + (notes != null ? "<p><strong>Reason:</strong> " + e(notes) + "</p>" : "")
            + "<p>Please visit the library or contact staff for more information.</p>",
        "Your borrow request for \"" + loan.bookTitle + "\" was not approved. " + (notes == null ? "" : notes));
  }

  private void send(String to, String subject, String body, String text) {
    if (props.mailFrom() == null || props.mailFrom().isBlank()) {
      log.info("[email] GMAIL_USER not set; skipping \"{}\" to {}", subject, to);
      return;
    }
    try {
      var msg = mail.createMimeMessage();
      var helper = new MimeMessageHelper(msg, true, "UTF-8");
      helper.setFrom(new InternetAddress(props.mailFrom(), "Usomi"));
      helper.setTo(to);
      helper.setSubject(subject);
      helper.setText(text, wrap(body));
      mail.send(msg);
    } catch (Exception ex) {
      log.error("[email] failed to send \"{}\" to {}: {}", subject, to, ex.getMessage());
    }
  }

  private String wrap(String body) {
    return """
        <!DOCTYPE html><html lang="en"><head><meta charset="UTF-8"/>
        <meta name="viewport" content="width=device-width, initial-scale=1.0"/>
        <style>
          body{margin:0;padding:0;background:%4$s;font-family:'Segoe UI',Helvetica,Arial,sans-serif}
          .wrapper{max-width:600px;margin:0 auto;background:#fff;border-radius:18px;overflow:hidden}
          .header{background:%1$s;padding:28px 32px}
          .header h1{margin:0;color:#fff;font-size:26px;font-weight:800;letter-spacing:-.5px}
          .header h1 span{color:%2$s}
          .header p{margin:4px 0 0;color:%3$s;font-size:12px;letter-spacing:.4px}
          .body{padding:32px;color:%1$s;font-size:15px;line-height:1.7}
          .body h2{color:%1$s;margin-top:0;font-size:22px}
          .cta{display:inline-block;margin:20px 0;padding:13px 30px;background:%2$s;color:#fff;
               text-decoration:none;border-radius:999px;font-weight:700;font-size:14px}
          .otp-box{margin:24px 0;padding:22px;background:%4$s;border:2px dashed %2$s;border-radius:14px;text-align:center}
          .otp-code{font-size:40px;font-weight:900;color:%1$s;letter-spacing:12px;font-family:monospace}
          .otp-note,.muted{font-size:12px;color:#6b6880}
          .title{font-size:18px;font-weight:700;color:%2$s}
          .stats{width:100%%;border-spacing:10px}
          .stats td{background:%4$s;border-radius:12px;padding:14px;text-align:center}
          .stats .num{font-size:24px;font-weight:800;color:%2$s}
          .stats .lbl{font-size:11px;color:#6b6880}
          .footer{padding:20px 32px;color:#9b98ad;font-size:12px;text-align:center}
        </style></head><body><div class="wrapper">
          <div class="header"><h1>usomi<span>.</span></h1><p>Read further. Learn louder.</p></div>
          <div class="body">%5$s</div>
          <div class="footer">© %6$s Usomi · Your library, everywhere.</div>
        </div></body></html>"""
        .formatted(INK, ORANGE, GOLD, PAPER, body, Year.now());
  }

  private static String cta(String label, String href) {
    return "<a class=\"cta\" href=\"" + e(href) + "\">" + e(label) + "</a>";
  }

  private static String stat(String num, String label) {
    return "<td><div class=\"num\">" + e(num) + "</div><div class=\"lbl\">" + label + "</div></td>";
  }

  private static String e(String s) {
    return s == null ? "" : HtmlUtils.htmlEscape(s);
  }
}
