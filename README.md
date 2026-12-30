# Météo Castellar (application Android)

Application Android native en Kotlin pour la station Ecowitt GW1100A de Castellar.

## Fonctionnalités de la version 1.0.0

- Connexion comme dans l'application Énergie : identifiants API saisis au premier lancement, puis ouverture automatique.
- Identifiants conservés dans `EncryptedSharedPreferences` et effacés à la déconnexion.
- Cinq sections avec menu inférieur : Température, Pluie, Vent, Pression et Soleil + UV.
- Animations natives dessinées avec `Canvas` et `ValueAnimator`, sans WebView.
- Vent actualisé toutes les 5 secondes et autres mesures toutes les 30 secondes lorsque l'application est visible.
- Actualisation manuelle par glissement vers le bas.
- Arrêt des appels et des animations en arrière-plan.
- Dernier relevé local affiché au maximum 30 minutes hors réseau, avec horodatage.
- Thème système par défaut et réglage Auto / Clair / Sombre dans Paramètres.
- Réduction ou désactivation des animations dans Paramètres.
- Distribution par APK direct via GitHub Actions.

Notifications et widget sont prévus après la version 1.0.

## API requise

L'application appelle :

`POST https://meteomaison.willy.re/home_assistant/meteo/api_mobile.php`

Corps JSON : `{"groupe":"tout"}`, `{"groupe":"vent"}` ou `{"groupe":"autres"}`.

Authentification Basic dans `Authorization` et `X-Auth-Mobile`.

**L'API mobile Météo doit être déployée séparément.** Les brouillons de l'API et de ses tests sont relus avant déploiement. Tant qu'elle n'est pas disponible, l'application affiche une erreur réseau ou HTTP, sans valeurs fictives.

L'application ne se connecte jamais directement à MariaDB et ne contient aucune clé interne.

## Structure

- `LoginActivity` : connexion et ouverture automatique.
- `MainActivity` : barre supérieure et navigation inférieure.
- `MeteoSectionFragment` : fragment commun aux cinq sections.
- `MeteoCanvasView` : cartes, capteurs et animations natives.
- `MainViewModel` : fusion des groupes, actualisations et état réseau.
- `Api.kt` : appel HTTPS et parsing de la réponse.
- `Prefs.kt` : identifiants chiffrés, préférences et cache de 30 minutes.
- `SettingsActivity` : thème, animations, test de connexion et déconnexion.

## Compilation avec GitHub Actions

Le workflow `.github/workflows/apk.yml` installe le SDK Android 36, Java 17 et Gradle 8.11.1, puis exécute les tests et le lint.

Sans secrets de signature, il produit l'artefact de debug `appli-meteo-debug-apk`. Avec les secrets, il produit aussi l'APK release signé `appli-meteo-apk`.

Le workflow utilise `setup-gradle`, comme les applications Énergie et Trajets. Un Gradle Wrapper pourra être ajouté lors d'une prochaine ouverture du projet dans Android Studio.

### Secrets GitHub requis pour la release

- `METEO_KEYSTORE_BASE64` : keystore encodé en Base64.
- `METEO_KEYSTORE_PASSWORD` : mot de passe du keystore.
- `METEO_KEY_ALIAS` : alias de la clé.
- `METEO_KEY_PASSWORD` : mot de passe de la clé.

Ne jamais committer le keystore, `cle.b64`, les mots de passe ou `local.properties`.

## Périmètre ultérieur

- Notifications.
- Widget d'écran d'accueil.
- Historique et graphiques.
- Archives et synthèses.
