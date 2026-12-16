{ config, lib, pkgs, ... }:
let
  cfg = config.programs.centuria-client;
  runtime = pkgs.callPackage ./runtime.nix { };
  launcher = pkgs.writeShellScriptBin "centuria-client" ''
    exec ${runtime}/bin/centuria-nixos ${lib.escapeShellArg cfg.packageDirectory} "$@"
  '';
  desktop = pkgs.makeDesktopItem {
    name = "CenturiaClient";
    desktopName = "Centuria Client";
    comment = "Centuria Minecraft launcher";
    exec = "${launcher}/bin/centuria-client";
    icon = "${cfg.packageDirectory}/centuria.png";
    categories = [ "Game" ];
    startupWMClass = "CenturiaClient";
    terminal = false;
  };
in {
  options.programs.centuria-client = {
    enable = lib.mkEnableOption "Centuria's NixOS runtime and desktop entry";
    packageDirectory = lib.mkOption {
      type = lib.types.str;
      example = "/home/alex/Applications/Centuria-Client-1.0.2-nixos-x86_64";
      description = "Absolute path to the extracted portable archive. This path is referenced, never copied into the Nix store.";
    };
  };
  config = lib.mkIf cfg.enable {
    assertions = [
      { assertion = pkgs.stdenv.hostPlatform.system == "x86_64-linux"; message = "Centuria's current binary package requires x86_64-linux."; }
      { assertion = lib.hasPrefix "/" cfg.packageDirectory; message = "Centuria packageDirectory must be an absolute path."; }
    ];
    environment.systemPackages = [ launcher desktop ];
  };
}
