# Landing page

Static one-page site for the Traincraft 26.2 port. Nuxt 4, Tailwind v4, no server runtime.

```
yarn install
yarn dev        # http://localhost:3000
yarn generate   # static output in .output/public
```

## Editing

`app/data/site.ts` holds every link, number and piece of section copy:

- `url` — feeds the canonical link, `og:url` and `og:image`; also hardcoded in `public/robots.txt`
  and `public/sitemap.xml`.
- `released` — `false` renders the download button disabled with the line "The port is not
  published yet." Set it to `true` and point `downloadUrl` at the release to switch it on.
- `stats`, `features`, `credits`, `icons` — the content of each section.

Page title, description, OpenGraph tags and the JSON-LD block live in `app/pages/index.vue`.

## Assets

`public/screenshots/` is empty: the gallery and the original mod's screenshots were removed. When
the mod's own shots are added, keep WebP at two widths per image (`name.webp` and `name@800.webp`) and
set a `gallery` array back in `app/data/site.ts`. Generate them from a PNG with:

```
magick <source>.png -resize 1600x -strip -quality 80 public/screenshots/<name>.webp
magick <source>.png -resize 800x  -strip -quality 78 public/screenshots/<name>@800.webp
```

There is no `public/og.jpg` for now either; the page carries no OpenGraph image until one is made
(1200x630, built from a screenshot with a Press Start 2P title composited over it). `public/icons/`
holds 16x16 item icons copied from
`../src/main/resources/assets/tc/textures/item/trains/`, rendered at 48px with
`image-rendering: pixelated`.

## Publishing

`docs/LICENSING.md` in this repository forbids publishing the port without written permission from
the Traincraft team. That applies to this page as much as to the jar.
