AMA Console v0.8.7

Deploy this Console package using the same procedure as prior AMA Console releases.
The package contains index.html and its release documentation at the package root.
The Console release version is declared once in index.html as AMA_CONSOLE_VERSION. There is no external console-version.js dependency.
No NAS service or Hubitat Parent update is included or required.

The Console is a single-page HTML application with its JavaScript and styles embedded in index.html. The hosting web server should revalidate index.html on each navigation (Cache-Control: no-cache) so the browser receives the current page. There are no separately hosted Console JavaScript or CSS assets requiring independent cache-busting URLs.
