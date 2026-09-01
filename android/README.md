# EKOLAN Collecte — application Android de collecte d'information géographique

APK autonome et légère (≈ 80 Ko) pour relever des points sur le terrain :
position GPS + formulaire d'attributs personnalisable, stockage local,
export **GeoJSON** / **CSV** vers QGIS, la carte EKOLAN ou un tableur.

**APK prêt à installer : [`dist/EKOLAN-Collecte-1.0.apk`](dist/EKOLAN-Collecte-1.0.apk)**

| | |
|---|---|
| Paquet | `org.ekolan.collecte` |
| Version | 1.0 (versionCode 1) |
| Android requis | 6.0 (API 23) minimum — testé jusqu'à `targetSdk` 33 |
| Taille | 82 Ko |
| Signature | v1 + v2 + v3, clé auto-signée « EKOLAN Collecte » |
| Réseau | facultatif (seul le fond de carte en ligne l'utilise) |

## Pourquoi pas un fork de QField ?

QField (https://github.com/opengisch/QField) est publié sous licence
**GPL-2.0-or-later** : en dériver une application est donc parfaitement
autorisé, à condition de publier les sources de la version modifiée sous la
même licence.

En pratique, ce n'est pas la bonne voie pour un besoin simple :

* QField est une application C++/Qt qui embarque **QGIS et GDAL/PROJ compilés
  pour Android**. Sa chaîne de compilation officielle repose sur des images
  Docker de plusieurs gigaoctets (SDK/NDK Android + Qt + QGIS) et un build
  complet dure plusieurs heures.
* Le résultat pèse 150 à 250 Mo par architecture.
* Surtout : **QField se personnalise sans toucher au code**. Les formulaires,
  les couches, les listes de valeurs et les contraintes viennent du projet
  QGIS (`.qgs`/`.qgz`) que l'on copie sur le téléphone (ou que l'on synchronise
  via QFieldCloud). Forker le code pour changer un formulaire serait du
  gaspillage.

Cette application-ci répond au besoin exprimé — « une APK de collecte
d'information géographique, personnalisée et simple » — avec le même
**modèle de travail** que QField (position + formulaire d'attributs + export
SIG), mais écrite spécifiquement pour EKOLAN : aucune dépendance externe,
démarrage instantané, et un formulaire que l'utilisateur modifie **depuis le
téléphone**.

## Fonctionnalités

* **Position GPS** : latitude, longitude, altitude, précision, fournisseur et
  nombre de mesures reçues ; la meilleure précision reçue est conservée.
* **Saisie manuelle** des coordonnées (degrés décimaux, virgule ou point) quand
  le GPS est indisponible ou pour corriger un point.
* **Formulaire personnalisable depuis l'application** (écran « Modèle de
  formulaire ») : champs texte, texte long, nombre, liste de choix, oui/non ;
  champ obligatoire ou non ; ordre modifiable. Modèle par défaut fourni
  (nom du site, catégorie, état, accessibilité, observations).
* **Photo du site** facultative (via l'appareil photo du téléphone).
* **Liste des points** : consultation, modification, suppression unitaire ou
  globale.
* **Carte** : fond OpenStreetMap (Leaflet) quand il y a du réseau, sinon
  **vue hors connexion** qui dessine les points à l'échelle avec barre
  d'échelle et emprise en coordonnées.
* **Export** : GeoJSON (WGS84, `crs:OGC:1.3:CRS84`) et CSV (UTF-8 avec BOM,
  lisible par Excel). L'enregistrement passe par le sélecteur de fichiers
  Android : Téléchargements, Drive, carte SD, etc.
* **100 % hors ligne** : base SQLite locale, aucun compte, aucun serveur.

## Installer sur le téléphone

1. Copier `dist/EKOLAN-Collecte-1.0.apk` sur le téléphone (câble USB,
   Bluetooth, Drive, ou téléchargement direct depuis GitHub).
2. Ouvrir le fichier avec l'explorateur de fichiers ou « Téléchargements ».
3. Android affiche « Pour votre sécurité, votre téléphone n'est pas autorisé à
   installer des applications inconnues provenant de cette source » :
   appuyer sur **Paramètres**, activer **Autoriser depuis cette source**,
   revenir en arrière puis **Installer**.
   *(Chemin équivalent : Paramètres → Applications → Accès spécial →
   Installer des applications inconnues.)*
4. Au premier lancement, accepter la demande d'accès à la position
   (« Pendant l'utilisation de l'application » suffit).
5. Sur certains appareils, Play Protect propose une analyse : choisir
   « Installer quand même » — l'APK est signée par une clé auto-signée, pas
   par un éditeur enregistré.

Désinstallation classique : appui long sur l'icône → Désinstaller.
Les données restent dans l'application : **exporter avant de désinstaller**.

## Utiliser sur le terrain

1. *(une fois)* **Modèle de formulaire** → adapter les champs à l'enquête.
2. **Nouveau point** → attendre que la précision descende (5–15 m en
   extérieur), remplir les champs, éventuellement une photo, **Enregistrer**.
3. Répéter. Tout reste sur le téléphone, sans réseau.
4. En fin de journée : **Exporter en GeoJSON** (pour le SIG) et/ou
   **en CSV** (pour le tableur).

### Réutiliser l'export dans la carte EKOLAN

Le GeoJSON exporté s'ouvre directement dans QGIS. Pour l'afficher dans la
carte web du dépôt (`map.html`, Leaflet) :

```js
fetch('ekolan_points_20260901_1830.geojson')
  .then(r => r.json())
  .then(gj => L.geoJSON(gj, {
    onEachFeature: (f, l) => l.bindPopup(f.properties.nom_du_site || 'point')
  }).addTo(map));
```

## Reconstruire l'APK

Le projet se compile **sans Gradle ni Android Studio**, uniquement avec les
outils packagés par Debian/Ubuntu :

```bash
sudo apt-get install -y aapt android-sdk-build-tools apksigner zipalign \
                        android-sdk-platform-23 libandroid-23-java default-jdk zip
cd android
./build.sh          # -> dist/EKOLAN-Collecte-1.0.apk
```

`build.sh` télécharge au premier lancement le compilateur DEX
(`com.jakewharton.android.repackaged:dalvik-dx` depuis Maven Central) dans
`tools/`, puis enchaîne : `aapt2 compile` → `aapt2 link` → `javac` →
`dx` → assemblage du zip → `zipalign` → `apksigner`.

La clé de signature est générée au premier build dans `keystore/ekolan.jks`
(non versionnée). **Conservez-la** : Android n'autorise la mise à jour d'une
application installée que si la nouvelle APK est signée avec la même clé.
Sinon, il faut désinstaller puis réinstaller (les données locales sont alors
perdues — exporter avant).

## Tests

12 tests fonctionnels s'exécutent sur la JVM avec Robolectric : ils démarrent
réellement les activités, simulent un point GPS, remplissent les formulaires
et vérifient la base et les exports.

```bash
sudo apt-get install -y maven openjdk-8-jdk-headless
cd android
./build.sh
JAVA_HOME=/usr/lib/jvm/java-8-openjdk-amd64 ./run-tests.sh
```

Couverture : démarrage de l'accueil, navigation, saisie manuelle,
réception d'un point GPS (précision/altitude enregistrées), champ obligatoire
refusé, modification d'un point existant, formulaire personnalisé
(liste de choix + oui/non), liste des points, carte en ligne et hors
connexion, structure GeoJSON et CSV, normalisation des clés d'attributs.

*(Robolectric 3.8 + JDK 8 : les versions plus récentes dépendent d'artefacts
`androidx.test` publiés uniquement sur le dépôt Maven de Google.)*

## Organisation des fichiers

```
android/
├── build.sh                    chaîne de build complète
├── run-tests.sh                exécution des tests JVM
├── app/
│   ├── AndroidManifest.xml     permissions, activités, SDK cibles
│   ├── res/                    libellé de l'app + icônes (issues de logo.jpg)
│   └── src/org/ekolan/collecte/
│       ├── MainActivity.java        accueil, exports GeoJSON/CSV
│       ├── CaptureActivity.java     fiche : GPS, formulaire, photo
│       ├── PointListActivity.java   liste, modification, suppression
│       ├── MapActivity.java         carte Leaflet / vue hors connexion
│       ├── FormEditorActivity.java  éditeur du modèle de formulaire
│       ├── OfflineMapView.java      rendu des points sans fond de carte
│       ├── Store.java               base SQLite locale
│       ├── Obs.java / Field.java / FormTemplate.java   modèle de données
│       ├── Exporter.java            génération GeoJSON et CSV
│       └── Ui.java                  interface construite en Java
├── test-jvm/                   tests Robolectric (Maven)
└── dist/                       APK signée
```

## Limites connues

* La photo utilise la miniature renvoyée par l'application appareil photo
  (image réduite). Une photo pleine résolution demanderait un `FileProvider`,
  donc la bibliothèque AndroidX — indisponible dans l'environnement de build
  utilisé ici.
* Le fond de carte en ligne a besoin d'Internet (tuiles OpenStreetMap et
  Leaflet via CDN) ; sans réseau, utiliser la vue hors connexion.
* Pas de synchronisation multi-appareils : l'échange se fait par les fichiers
  exportés.
* Le code est compilé contre `android.jar` API 23 (seule version packagée par
  Debian) et déclare `targetSdk 33` ; l'application n'utilise donc que des API
  disponibles depuis Android 6.
