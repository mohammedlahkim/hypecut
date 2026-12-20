# Mettre HYPECLUTCH en ligne

Ce guide met l'application sur un serveur, avec ton nom de domaine et le cadenas HTTPS.
Tout tourne dans Docker : la base de données, le backend, les pages et Caddy (la « porte d'entrée » qui obtient le certificat HTTPS tout seul).

Compte une heure la première fois, dont 20 minutes d'attente pendant que le serveur prépare tout.

---

## 1. Ce qu'il faut acheter

| Quoi | Conseil | Prix indicatif |
|---|---|---|
| **Un serveur (VPS)** sous Ubuntu 24.04 | **4 processeurs, 8 Go de mémoire, 80 Go de disque** au minimum. Les sous-titres (Whisper) utilisent beaucoup le processeur. Hetzner (CX32 ou CPX31), OVH, Scaleway… | 8 à 15 € / mois |
| **Un nom de domaine** | Chez OVH, Cloudflare, Namecheap… | 10 € / an |
| **Un service d'emails** (pour « mot de passe oublié ») | Brevo, Resend, Mailgun… Ils te donnent des réglages « SMTP ». | gratuit au début |

## 2. Faire pointer le domaine vers le serveur

Chez ton fournisseur de domaine, dans la zone DNS, crée un enregistrement :

- type **A**, nom `@` (ou un sous-domaine comme `app`), valeur = **l'adresse IP du serveur**.

Attends quelques minutes : `ping ton-domaine.com` doit répondre avec l'IP du serveur.

## 3. Préparer le serveur

Connecte-toi (le fournisseur te donne la commande, par exemple `ssh root@1.2.3.4`), puis :

```bash
curl -fsSL https://get.docker.com | sh          # installe Docker
ufw allow 22 && ufw allow 80 && ufw allow 443   # ouvre seulement SSH et le web
ufw --force enable
git clone https://github.com/mohammedlahkim/hypecut.git
cd hypecut/deploy
cp .env.example .env
nano .env                                        # remplis le fichier (voir étape 4)
```

Si le dépôt GitHub est privé, GitHub demandera un « personal access token » à la place du mot de passe.

## 4. Remplir `deploy/.env`

Le minimum pour démarrer :

- `HYPECUT_DOMAIN` : ton domaine, sans `https://`
- `POSTGRES_PASSWORD` : un long mot de passe au hasard (`openssl rand -hex 24` en donne un)

Le reste est optionnel : chaque fonction s'active dès que ses clés sont remplies (voir étape 7).
**Ne mets jamais ce fichier sur GitHub** (il est déjà ignoré).

**Avant d'ouvrir au public**, remplis aussi ton nom, ton email de contact et ton pays dans
`frontend/src/app/pages/legal/legal-details.ts` : ils s'affichent dans la politique de confidentialité
et les conditions d'utilisation (`/privacy` et `/terms`). La loi, Google et TikTok les demandent.

## 5. Lancer

```bash
docker compose up -d --build
```

La première fois, c'est long (15 à 25 minutes) : le serveur construit FFmpeg avec la transcription
et télécharge le modèle des sous-titres (488 Mo). Les fois suivantes, c'est rapide.

Pour suivre : `docker compose logs -f backend` (Ctrl+C pour sortir, l'application continue).

Ensuite, ouvre `https://ton-domaine.com` : la page d'accueil s'affiche avec le cadenas.

## 6. Sauvegardes et mises à jour

**Sauvegarde chaque nuit** de la base de données (on garde 14 jours) :

```bash
chmod +x backup.sh update.sh
crontab -e
# ajoute cette ligne (remplace le chemin par le tien) :
30 3 * * * /root/hypecut/deploy/backup.sh >> /root/hypecut/deploy/backups/backup.log 2>&1
```

Copie de temps en temps le dossier `deploy/backups` ailleurs que sur le serveur (ton PC, un stockage en ligne) :
si le serveur disparaît, les sauvegardes aussi.

**Mettre à jour** après de nouveaux changements sur GitHub :

```bash
./update.sh     # sauvegarde, récupère le code, reconstruit, redémarre
```

Les comptes restent connectés pendant une mise à jour.

## 7. Les clés de chaque service

Partout où on te demande une « adresse de redirection » ou un « webhook », remplace `ton-domaine.com` par ton domaine.
Après avoir changé `.env` : `docker compose up -d` pour que le backend les prenne.

| Fonction | Où créer les clés | Adresse à déclarer | Dans `.env` |
|---|---|---|---|
| Chat Kick | kick.com → Settings → Developer | webhook : `https://ton-domaine.com/api/webhooks/kick` (événements du chat) | `KICK_CLIENT_ID`, `KICK_CLIENT_SECRET` |
| Chat YouTube | console.cloud.google.com → activer « YouTube Data API v3 » → Identifiants → clé API | — | `YOUTUBE_API_KEY` |
| Clips Twitch | dev.twitch.tv/console | `https://ton-domaine.com/api/twitch/callback` | `TWITCH_CLIENT_ID`, `TWITCH_CLIENT_SECRET` |
| Publier sur YouTube Shorts | Google Cloud → Identifiants → « ID client OAuth » (application Web) | `https://ton-domaine.com/api/publish/youtube/callback` | `YOUTUBE_CLIENT_ID`, `YOUTUBE_CLIENT_SECRET` |
| Brouillons TikTok | developers.tiktok.com → une app avec **Login Kit** + **Content Posting API** | `https://ton-domaine.com/api/publish/tiktok/callback` | `TIKTOK_CLIENT_KEY`, `TIKTOK_CLIENT_SECRET` |
| Paiements | app.lemonsqueezy.com | webhook : `https://ton-domaine.com/api/billing/webhook` | `LEMONSQUEEZY_*` |
| Mot de passe oublié | ton service d'emails → réglages SMTP | — | `SMTP_HOST`, `SMTP_USER`, `SMTP_PASSWORD`, `MAIL_FROM` |

### YouTube : la validation de Google

Tant que Google n'a pas validé l'app, l'écran de consentement est en mode **« Test »** :

- seuls les comptes Google que tu ajoutes comme **utilisateurs test** (max 100) peuvent se connecter ;
- la connexion expire au bout de **7 jours** : il faut cliquer à nouveau sur « Connect » dans Settings.

Pour l'ouvrir à tout le monde, demande la validation dans Google Cloud (« Écran de consentement OAuth » → « Publier l'app »). Google demande :

1. ton domaine vérifié dans **Google Search Console** ;
2. les liens de la page d'accueil, de `/privacy` et de `/terms`, sur ce domaine ;
3. une **vidéo en anglais** (YouTube non répertoriée) qui montre : la connexion à YouTube depuis Settings, l'écran de Google avec la permission demandée, puis la publication d'un clip ;
4. une phrase qui explique pourquoi l'app a besoin de `youtube.upload` : *« HYPECLUTCH uploads the vertical clip the user chose to their own channel, only when they press Post. It never reads, edits or deletes their videos. »*

Compte quelques jours à quelques semaines. Limite : environ **100 vidéos par jour pour toute l'application** ;
au-delà, il faut demander plus de quota à Google (formulaire d'audit).

### TikTok : la validation

TikTok refuse `localhost` : la publication TikTok ne marche **que sur le serveur**, en HTTPS.
Dans l'app TikTok, déclare l'adresse de redirection et vérifie ton domaine. Tant que l'app n'est pas validée,
seuls les comptes ajoutés comme testeurs (« Sandbox ») peuvent se connecter. Pour la validation,
TikTok demande aussi une vidéo de démonstration et les liens `/privacy` et `/terms`.
Une fois l'app validée : 5 brouillons en attente maximum par personne et par jour (règle de TikTok).

## 8. À savoir

- **Sur le serveur, le dossier `videos` et l'auto-clip depuis OBS sont désactivés** : ils lisent des fichiers sur l'ordinateur de la personne, ce qui n'a de sens que quand HYPECLUTCH tourne chez elle. En ligne, on filme avec l'**enregistreur de clips** de la page du stream (dans le navigateur).
- **Les vieux clips sont effacés** après `HYPECUT_KEEP_CLIPS_DAYS` jours (30 par défaut), sinon le disque se remplit. La page Clips le dit aux utilisateurs.
- **Le quota du chat YouTube** (≈ 5 h de chat par jour) est partagé par **tous** les utilisateurs du serveur.
- **Après un redémarrage**, la surveillance des chats en cours s'arrête : il faut relancer « Watch » sur les streams.
- **Les clés de connexion** (Twitch, YouTube, TikTok) sont dans la base de données : protège bien le serveur (mot de passe SSH fort ou clé SSH, mises à jour d'Ubuntu).
- **Sauvegardes** : seule la base de données est sauvegardée, pas les vidéos.

## 9. Si quelque chose ne marche pas

```bash
docker compose ps                 # chaque service doit être "running" (ou "healthy")
docker compose logs -f backend    # les messages du backend
docker compose logs -f web        # HTTPS : un domaine mal pointé apparaît ici
docker compose restart backend
```

- **Pas de cadenas / page qui ne charge pas** : le domaine ne pointe pas encore vers le serveur (étape 2), ou les ports 80 et 443 sont fermés.
- **« Emails are not set up »** : les réglages SMTP de `.env` sont vides ou faux.
- **Une connexion YouTube / TikTok échoue** : l'adresse de redirection déclarée chez eux doit être exactement celle du tableau de l'étape 7.
