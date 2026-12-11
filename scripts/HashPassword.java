import java.io.Console;

import org.springframework.security.crypto.bcrypt.BCrypt;

/**
 * Makes the owner's password hash for the host's settings (#32). It asks for
 * the password without showing it, and prints only its BCrypt hash: the
 * password itself is never written anywhere. See docs/deploy.md for how to
 * run it.
 */
public class HashPassword {

    public static void main(String[] args) {
        Console console = System.console();
        String password = console != null
                ? new String(console.readPassword("Owner password (not shown): "))
                : args[0];  // for a check without a terminal only
        if (password.length() < 12) {
            System.err.println("Use at least 12 characters.");
            System.exit(1);
        }
        System.out.println(BCrypt.hashpw(password, BCrypt.gensalt(12)));
    }
}
