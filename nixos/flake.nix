{
  description = "Centuria's NixOS compatibility runtime (application and user data stay outside the Nix store)";

  inputs.nixpkgs.url = "https://releases.nixos.org/nixos/26.11/nixos-26.11.2320.ff8c1669a92f/nixexprs.tar.xz";

  outputs = { self, nixpkgs }:
    let
      system = "x86_64-linux";
      pkgs = import nixpkgs { inherit system; };
      runtime = pkgs.callPackage ./runtime.nix { };
    in {
      packages.${system} = {
        default = runtime;
        centuria-nixos = runtime;
      };
      apps.${system}.default = {
        type = "app";
        program = "${runtime}/bin/centuria-nixos";
      };
      nixosModules.default = import ./module.nix;
    };
}
