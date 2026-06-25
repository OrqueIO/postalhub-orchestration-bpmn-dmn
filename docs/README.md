# Documentation Architecture - postalhub Pricing Example

## 📁 Fichiers Disponibles

| Fichier | Audience | Contenu |
|---------|----------|---------|
| **ARCHITECTURE-RESUME.md** | 👔 **Manager / Direction** | Vue synthétique, bénéfices business, métriques |
| **architecture-globale.md** | 👥 Équipe technique | Vue d'ensemble composants + communications |
| **flux-metier-shipment.md** | 👥 Équipe produit | Séquence détaillée traitement shipment |
| **architecture-technique-detaillee.md** | 💻 Développeurs | Détails BPMN/DMN/Kafka/Services |
| **infrastructure-docker.md** | 🔧 DevOps | Containers, réseau, volumes, déploiement |

## 🎨 Comment Visualiser les Diagrammes Mermaid

### Option 1: GitHub (Automatique) ✅ **Recommandé**

Commitez et pushez ces fichiers sur GitHub. Les diagrammes Mermaid s'affichent **automatiquement** !

```bash
git add docs/
git commit -m "docs: add architecture diagrams"
git push origin main
```

Puis ouvrez les fichiers .md directement sur GitHub.

### Option 2: Visual Studio Code

**1. Installer l'extension Mermaid:**
- Ouvrir VSCode
- Extensions (Ctrl+Shift+X)
- Chercher "Markdown Preview Mermaid Support"
- Installer

**2. Prévisualiser:**
- Ouvrir un fichier .md
- Clic droit → "Open Preview" (ou Ctrl+Shift+V)

### Option 3: Mermaid Live Editor (En Ligne)

**URL**: https://mermaid.live

**Étapes:**
1. Copier le code Mermaid (entre ```mermaid et ```)
2. Coller dans l'éditeur en ligne
3. Le diagramme s'affiche instantanément
4. **Exporter** en PNG/SVG via le bouton "Actions"

### Option 4: Typora (Éditeur Markdown Avancé)

**URL**: https://typora.io

- Support natif de Mermaid
- Export PDF, PNG, HTML
- Interface WYSIWYG

### Option 5: draw.io (Pour Édition Manuelle)

Si vous préférez dessiner manuellement:

**URL**: https://app.diagrams.net

Template disponible : `architecture-template.drawio` (à créer)

## 📤 Exporter en Images (PNG/SVG/PDF)

### Méthode 1: Mermaid CLI

**Installation:**
```bash
npm install -g @mermaid-js/mermaid-cli
```

**Conversion:**
```bash
# PNG
mmdc -i architecture-globale.md -o architecture-globale.png

# SVG (vectoriel, meilleure qualité)
mmdc -i architecture-globale.md -o architecture-globale.svg

# PDF
mmdc -i architecture-globale.md -o architecture-globale.pdf
```

### Méthode 2: Mermaid Live Editor

1. Ouvrir https://mermaid.live
2. Coller le code Mermaid
3. Clic sur "Actions" → "Download PNG/SVG"

### Méthode 3: VSCode + Extension

**Extension**: "Markdown PDF"

1. Installer "Markdown PDF"
2. Ouvrir le fichier .md
3. Ctrl+Shift+P → "Markdown PDF: Export (png)"

## 🎯 Recommandations d'Usage

### Pour une Présentation PowerPoint

**Meilleure approche:**
1. Exporter les diagrammes en **SVG** (qualité parfaite, redimensionnable)
2. Importer dans PowerPoint
3. Ajouter animations et annotations

**Fichiers recommandés:**
- **ARCHITECTURE-RESUME.md** → Slide 1 (vue globale)
- **flux-metier-shipment.md** → Slide 2 (diagramme de séquence)
- **architecture-globale.md** → Slide 3 (composants)

### Pour Documentation Confluence/Wiki

**Meilleure approche:**
1. Copier tout le contenu .md (y compris code Mermaid)
2. Coller directement dans Confluence
3. Utiliser le macro "Mermaid" ou "Code Block (mermaid)"

**Alternative:** Exporter en PNG et insérer comme image

### Pour Revue Technique

**Fichier recommandé:** `architecture-technique-detaillee.md`

Partager via GitHub ou export PDF.

## 🔧 Personnalisation des Diagrammes

### Modifier les Couleurs

Dans le code Mermaid, chercher les `classDef` :

```mermaid
classDef clientStyle fill:#e1f5ff,stroke:#01579b,stroke-width:2px
```

Modifier les couleurs hexadécimales.

### Ajouter des Composants

Éditer directement le code Mermaid dans les fichiers .md.

**Documentation Mermaid:** https://mermaid.js.org/intro/

### Créer un Nouveau Diagramme

Template minimal:

```markdown
# Mon Diagramme

## Description

...

## Diagramme

\```mermaid
graph TB
    A[Composant A] --> B[Composant B]
    B --> C[Composant C]
\```
```

## 📚 Ressources Supplémentaires

### Documentation Mermaid
- **Syntaxe**: https://mermaid.js.org/intro/syntax-reference.html
- **Exemples**: https://mermaid.js.org/syntax/examples.html
- **Live Editor**: https://mermaid.live

### Outils Alternatifs
- **PlantUML**: https://plantuml.com (plus puissant, syntaxe différente)
- **Excalidraw**: https://excalidraw.com (dessin main levée)
- **Lucidchart**: https://lucidchart.com (professionnel, payant)

### Modèles Architecture
- **C4 Model**: https://c4model.com (standard architecture logicielle)
- **Arc42**: https://arc42.org (template documentation)

## ❓ FAQ

### Q: Les diagrammes ne s'affichent pas dans mon éditeur

**R:** Votre éditeur ne supporte probablement pas Mermaid nativement. Utilisez:
- VSCode + extension "Markdown Preview Mermaid Support"
- GitHub (affichage automatique)
- Mermaid Live Editor en ligne

### Q: Comment partager avec quelqu'un qui n'a pas d'outils techniques ?

**R:** Exportez en **PDF** ou **PNG** :
```bash
mmdc -i ARCHITECTURE-RESUME.md -o ARCHITECTURE-RESUME.pdf
```

### Q: Puis-je modifier les diagrammes avec un outil graphique ?

**R:** Oui, mais vous perdrez la synchro avec le code Mermaid :
1. Exporter en SVG
2. Importer dans Inkscape ou Illustrator
3. Éditer graphiquement

**Alternative recommandée:** Modifier directement le code Mermaid (plus maintenable).

### Q: Comment versionner ces diagrammes ?

**R:** Les fichiers .md sont dans Git → versioning automatique !

```bash
git log -- docs/architecture-globale.md
```

---

**Maintenu par:** Équipe postalhub
**Dernière mise à jour:** 2026-04-10
