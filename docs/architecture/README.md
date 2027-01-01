# Architecture diagrams

The `.mmd` files are editable Mermaid sources. PNGs are embedded by the root README.

Regenerate every image with Mermaid CLI 12.2.0:

```sh
for source in docs/architecture/*.mmd; do
  npx --yes @mermaid-js/mermaid-cli@12.2.0 -i "$source" -o "${source%.mmd}.png" -b white -s 1.5
done
```

Keep labels and relationships aligned with the implementation when changing either the code or these diagrams.
