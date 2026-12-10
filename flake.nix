{
  description = "NettyMVC development environment";

  inputs.nixpkgs.url = "github:NixOS/nixpkgs/nixos-26.11";

  outputs =
    { self, nixpkgs }:
    let
      # nixpkgs 26.11 dropped x86_64-darwin, so the flake does not advertise it.
      systems = [
        "aarch64-linux"
        "x86_64-linux"
        "aarch64-darwin"
      ];

      # Maven 3.6.3 is the last release that runs this project's impsort step
      # (see issue #13). Build it from the official binary distribution instead
      # of overriding nixpkgs' Maven, which is built from source.
      maven-3-6-3 =
        pkgs:
        pkgs.stdenv.mkDerivation (finalAttrs: {
          pname = "apache-maven";
          version = "3.6.3";

          src = pkgs.fetchurl {
            url = "https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/${finalAttrs.version}/apache-maven-${finalAttrs.version}-bin.tar.gz";
            hash = "sha256-Jq2R11GzqaUwh676dD9OFqF3QdORWyGc90ESv4ekOMU=";
          };

          nativeBuildInputs = [ pkgs.makeWrapper ];

          installPhase = ''
            runHook preInstall
            mkdir -p $out
            cp -a $PWD/. $out/
            for bin in mvn mvnDebug; do
              wrapProgram $out/bin/$bin \
                --set JAVA_HOME ${pkgs.jdk8.home} \
                --prefix PATH : ${pkgs.jdk8}/bin
            done
            runHook postInstall
          '';

          meta = {
            description = "Apache Maven 3.6.3, pinned for NettyMVC";
            homepage = "https://maven.apache.org/";
            license = pkgs.lib.licenses.asl20;
            platforms = pkgs.lib.platforms.unix;
          };
        });

      eachSystem = f: nixpkgs.lib.genAttrs systems (system: f nixpkgs.legacyPackages.${system});
    in
    {
      devShells = eachSystem (
        pkgs:
        let
          maven = maven-3-6-3 pkgs;
        in
        {
          default = pkgs.mkShell {
            packages = [
              pkgs.jdk8
              maven
            ];

            JAVA_HOME = pkgs.jdk8.home;

            shellHook = ''
              echo "NettyMVC dev shell"
              echo "  $(java -version 2>&1 | head -n1)"
              echo "  $(mvn -v | head -n1)"
            '';
          };
        }
      );

      checks = eachSystem (
        pkgs:
        let
          maven = maven-3-6-3 pkgs;
        in
        {
          # Proves the dev shell really contains the pinned toolchain.
          toolchain = pkgs.runCommand "nettymvc-toolchain-check" { } ''
            ${pkgs.jdk8}/bin/java -version 2>&1 | grep -q '1\.8\.0'
            ${maven}/bin/mvn -v | grep -q 'Apache Maven 3\.6\.3'
            ${maven}/bin/mvn -v | grep -q 'Java version: 1\.8'
            touch $out
          '';
        }
      );

      formatter = eachSystem (pkgs: pkgs.nixfmt-rfc-style);
    };
}
