BEGIN {
  in_dep = 0
  in_parent = 0
  proj_snapshot = 0
  dep_art = "unknown"
  dep_ver = ""
  dep_line = 1
}

FNR == 1 {
  in_dep = 0
  in_parent = 0
  proj_snapshot = 0
  dep_art = "unknown"
  dep_ver = ""
  dep_line = 1
}

{
  line = $0
  low = tolower(line)

  if (index(low, "<parent>") > 0) {
    in_parent = 1
  }
  if (index(low, "</parent>") > 0) {
    in_parent = 0
  }

  if (!in_parent && !in_dep && match(line, /<version>[^<]+<\/version>/)) {
    v = substr(line, RSTART + 9, RLENGTH - 19)
    if (index(toupper(v), "-SNAPSHOT") > 0) {
      proj_snapshot = 1
    }
  }
  if (match(line, /^[[:space:]]*version[[:space:]]*=/) && index(toupper(line), "-SNAPSHOT") > 0) {
    proj_snapshot = 1
  }

  if (index(low, "http://") > 0 && (index(low, "<url>") > 0 || index(low, "url") > 0 || index(low, "maven") > 0)) {
    printf("%s:%d: SK008-R02 Repository uses plain HTTP URL\n", FILENAME, FNR)
    found = 1
  }

  if (index(low, "<dependency>") > 0) {
    in_dep = 1
    dep_art = "unknown"
    dep_ver = ""
    dep_line = FNR
  }
  if (in_dep && match(line, /<artifactId>[^<]+<\/artifactId>/)) {
    dep_art = substr(line, RSTART + 12, RLENGTH - 25)
  }
  if (in_dep && match(line, /<version>[^<]+<\/version>/)) {
    dep_ver = substr(line, RSTART + 9, RLENGTH - 19)
    dep_line = FNR
  }
  if (in_dep && index(low, "</dependency>") > 0) {
    if (dep_ver == "" || dep_ver == "LATEST" || dep_ver == "RELEASE" || index(dep_ver, "+") > 0 || index(dep_ver, "*") > 0) {
      printf("%s:%d: SK008-R01 Dependency '%s' uses floating or missing version '%s'\n", FILENAME, dep_line, dep_art, dep_ver)
      found = 1
    }
    if (!proj_snapshot && index(toupper(dep_ver), "-SNAPSHOT") > 0) {
      printf("%s:%d: SK008-R06 Release build depends on SNAPSHOT version '%s' for '%s'\n", FILENAME, dep_line, dep_ver, dep_art)
      found = 1
    }
    in_dep = 0
  }

  if (match(line, /(implementation|api|compileOnly|runtimeOnly|testImplementation)[[:space:]]*\(?[[:space:]]*['"][^'"]+:[^'"]+:[^'"]+['"]/)) {
    seg = substr(line, RSTART, RLENGTH)
    n = split(seg, parts, ":")
    if (n >= 3) {
      ver = parts[3]
      gsub(/['")[:space:]]/, "", ver)
      if (ver == "LATEST" || ver == "RELEASE" || index(ver, "+") > 0 || index(ver, "*") > 0) {
        printf("%s:%d: SK008-R01 Gradle dependency uses floating version '%s'\n", FILENAME, FNR, ver)
        found = 1
      }
      if (!proj_snapshot && index(toupper(ver), "-SNAPSHOT") > 0) {
        printf("%s:%d: SK008-R06 Release Gradle build depends on SNAPSHOT version '%s'\n", FILENAME, FNR, ver)
        found = 1
      }
    }
  }
}

END {
  if (found) {
    exit 1
  }
  exit 0
}
