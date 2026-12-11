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

      eachSystem = f: nixpkgs.lib.genAttrs systems (system: f nixpkgs.legacyPackages.${system});
    in
    {
      devShells = eachSystem (
        pkgs:
        let
          maven = pkgs.maven;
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
          maven = pkgs.maven;
        in
        {
          # Proves the dev shell really contains the pinned toolchain.
          toolchain = pkgs.runCommand "nettymvc-toolchain-check" { } ''
            ${pkgs.jdk8}/bin/java -version 2>&1 | grep -q '1\.8\.0'
            ${maven}/bin/mvn -v | grep -q 'Apache Maven ${maven.version}'
            ${maven}/bin/mvn -v | grep -q 'Java version: 1\.8'
            touch $out
          '';
        }
      );

      formatter = eachSystem (pkgs: pkgs.nixfmt);
    };
}
