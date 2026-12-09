# Lakehead Students Shop

A desktop marketplace where Lakehead University students can buy and sell used items such as textbooks, electronics and furniture.

Built by Halal Engineering for COMP 3415 Software Engineering, Fall 2026.

## Why

Students need an easy way to buy and sell within their campus community. Marketplaces like Facebook and Kijiji are broad, not tailored to students, and open to anyone.

## Features

- Create an account with a Lakehead University email and log in
- Browse and search listings
- View listing details (double-click a row)
- Create, edit and delete your own listings
- Message a seller and reply from your inbox

## How to run

You need **JDK 17 or newer**. You do not need to run a server or set up a database. The app connects to our hosted backend, so you need an internet connection.

1. Clone the repository and open the project folder:

```
git clone https://github.com/ShaanNabi/Lakehead_Students_Shop.git
cd Lakehead_Students_Shop
```

2. Compile:

```
javac -encoding UTF-8 -cp "lib/*" -d out src/*.java
```

3. Run on Windows:

```
java -cp "out;lib/*" main
```

Run on macOS or Linux:

```
java -cp "out:lib/*" main
```

4. The login screen opens. Select **Create an account** and use an `@lakeheadu.ca` email with a password of at least 8 characters.

If the first login is slow or fails, wait a minute and try again while the server starts up.

## How it works

```
Java Swing app  ->  Flask API (hosted on Render)  ->  Supabase (PostgreSQL)
```

- The Java app handles the screens and sends HTTP requests.
- Flask checks the input and login, then runs the database queries.
- Supabase stores accounts, listings and messages.
- Passwords are stored as salted PBKDF2 hashes, never as plain text.

## Team

| Member | Main contributions |
|---|---|
| Ahmed Ikki | Java Swing GUI, connecting the layers, reports and presentations |
| Zackary Hughes-Junkala | Login screen, cloud database, refactoring, posting, editing and deleting listings |
| Shaan Nabi | Original SQLite database and Python Flask backend |
| Muhid Shafqat | Messaging |