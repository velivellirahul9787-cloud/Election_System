
# Election System (Java, Maven)

Implements the election system from your brief:

- Regions define their own subset of contestants (A–Y).
- Votes appear between `//` markers; file ends with `&&`.
- Invalid when: voter votes in multiple regions, 0 or >3 preferences, or pref not contesting in that region.
- Scoring: 3/2/1 for 1st/2nd/3rd.
- Chief Officer: highest overall points (tie → lexicographically smallest).
- Regional Head: per region (excluding Chief Officer), highest region points (tie → lexicographically smallest); if none, `None 0`.

## Requirements
- Java 17+
- Maven 3.8+

## Build
```bash
mvn -q -DskipTests package
```

## Run
```bash
java -jar target/election-system-java-1.0.0.jar sample_voting.dat
```

## Test
```bash
mvn -q test
```

## Git (push to GitHub)
1. Create an empty public repo on GitHub (no README).
2. In this folder:
   ```bash
   git init
   git add .
   git commit -m "Election system (Java)"
   git branch -M main
   git remote add origin https://github.com/<your-username>/<your-repo>.git
   git push -u origin main
   ```
