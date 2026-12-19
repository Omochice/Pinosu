{
  description = "Pinosu, a decentralized feed reader and web bookmark app for Android using Nostr";

  inputs = {
    nixpkgs.url = "github:nixos/nixpkgs?ref=nixpkgs-unstable";
    flake-utils.url = "github:numtide/flake-utils";
    treefmt-nix = {
      url = "github:numtide/treefmt-nix";
      inputs.nixpkgs.follows = "nixpkgs";
    };
    nur-packages = {
      url = "github:Omochice/nur-packages";
      inputs.nixpkgs.follows = "nixpkgs";
    };
    git-hooks = {
      url = "github:cachix/git-hooks.nix";
      inputs.nixpkgs.follows = "nixpkgs";
    };
  };

  outputs =
    {
      self,
      nixpkgs,
      treefmt-nix,
      flake-utils,
      nur-packages,
      git-hooks,
    }:
    flake-utils.lib.eachDefaultSystem (
      system:
      let
        pkgs = import nixpkgs {
          inherit system;
          config = {
            allowUnfree = true;
            android_sdk.accept_license = true;
          };
          overlays = [
            nur-packages.overlays.default
          ];
        };
        jdk = pkgs.temurin-bin-21;
        androidSdk =
          (pkgs.androidenv.composeAndroidPackages {
            platformVersions = [ "37.2" ];
            buildToolsVersions = [ "36.0.0" ];
            includeCmake = false;
          }).androidsdk;
        treefmt = treefmt-nix.lib.evalModule pkgs (
          { ... }:
          let
            rumdlConfig = (pkgs.formats.toml { }).generate "rumdl.toml" {
              # keep-sorted start
              MD004.style = "dash";
              MD007.indent = 4;
              MD007.style = "fixed";
              MD041.enabled = false;
              MD049.style = "underscore";
              MD050.style = "asterisk";
              MD055.style = "leading-and-trailing";
              MD060.enabled = true;
              MD060.style = "aligned";
              MD077.enabled = false;
              global.line_length = 0;
              # keep-sorted end
            };
          in
          {
            # .git is a file in a linked worktree, so the default .git/config would make treefmt format the main checkout instead.
            projectRootFile = "flake.nix";
            settings.global.excludes = [
              # keep-sorted start
              "CHANGELOG.md"
              "detekt-baseline*.xml"
              "doc/design.pen"
              # keep-sorted end
            ];
            settings.formatter = {
              # keep-sorted start block=yes
              # Not enabled through programs.formatjson5, which treefmt-nix marks as broken.
              formatjson5 = {
                command = pkgs.lib.getExe pkgs.formatjson5;
                options = [
                  "--replace"
                  "--indent"
                  "2"
                ];
                includes = [ "*.json5" ];
              };
              rumdl-format.options = [
                "--config"
                (toString rumdlConfig)
              ];
              toml-sort.options = [
                "--sort-table-keys"
                "--sort-inline-tables"
              ];
              # keep-sorted end
            };
            programs = {
              # keep-sorted start block=yes
              biome = {
                enable = true;
                formatCommand = "format";
                includes = [ "*.json" ];
                settings = {
                  formatter.enabled = false;
                  json.formatter = {
                    enabled = true;
                    indentWidth = 2;
                    bracketSpacing = true;
                    indentStyle = "space";
                  };
                };
              };
              keep-sorted.enable = true;
              ktfmt.enable = true;
              nixfmt.enable = true;
              rumdl-format.enable = true;
              tombi.enable = true;
              toml-sort.enable = true;
              typos.enable = true;
              yamlfmt = {
                enable = true;
                settings = {
                  formatter = {
                    type = "basic";
                    retain_line_breaks_single = true;
                  };
                };
              };
              # keep-sorted end
            };
          }
        );
        gitleaksConfig = (pkgs.formats.toml { }).generate "gitleaks.toml" {
          extend.useDefault = true;
          allowlists = [
            {
              description = "Pen writes a fileToken into the design file when it saves";
              targetRules = [ "generic-api-key" ];
              condition = "AND";
              regexTarget = "line";
              regexes = [ ''"fileToken"'' ];
              paths = [ ''^doc/design\.pen$'' ];
            }
          ];
        };
        pre-commit-check = git-hooks.lib.${system}.run {
          src = ./.;
          package = pkgs.prek;
          hooks = {
            # Claude Code sets CLAUDECODE; humans are covered by the pre-push hook
            gitleaks-commit = {
              enable = true;
              name = "gitleaks (claude commit)";
              entry = pkgs.lib.getExe (
                pkgs.writeShellApplication {
                  name = "gitleaks-when-claude";
                  runtimeInputs = [ pkgs.gitleaks ];
                  text = ''
                    if [ -z "''${CLAUDECODE:-}" ]; then
                      exit 0
                    fi
                    gitleaks git --config ${gitleaksConfig} --pre-commit --staged --no-banner --redact
                  '';
                }
              );
              pass_filenames = false;
              stages = [ "pre-commit" ];
            };
            gitleaks-push = {
              enable = true;
              name = "gitleaks";
              entry = pkgs.lib.getExe (
                pkgs.writeShellApplication {
                  name = "gitleaks-pushed-commits";
                  runtimeInputs = [ pkgs.gitleaks ];
                  text = ''
                    is_commit() {
                      [ -n "$1" ] && git rev-parse --verify --quiet "$1^{commit}" >/dev/null
                    }
                    if ! is_commit "''${PRE_COMMIT_FROM_REF:-}" || ! is_commit "''${PRE_COMMIT_TO_REF:-}"; then
                      exec gitleaks git --config ${gitleaksConfig} --no-banner --redact
                    fi
                    exec gitleaks git --config ${gitleaksConfig} --no-banner --redact \
                      --log-opts="$PRE_COMMIT_FROM_REF..$PRE_COMMIT_TO_REF"
                  '';
                }
              );
              pass_filenames = false;
              stages = [ "pre-push" ];
            };
            treefmt = {
              enable = true;
              packageOverrides.treefmt = treefmt.config.build.wrapper;
              stages = [ "pre-push" ];
            };
          };
        };
        # A setup hook keeps a variable next to the store path it points at.
        # Setting it on mkShell would pull that path into every dev shell, including the ones that only lint.
        exportInDevShell =
          name: value:
          pkgs.makeSetupHook { name = "export-${name}"; } (
            pkgs.writeText "export-${name}.sh" ''
              export ${name}=${value}
            ''
          );
        devPackages = rec {
          # keep-sorted start block=yes
          actions = with pkgs; [
            actionlint
            ghalint
            zizmor
          ];
          # A single expression, because keep-sorted would sort a trailing `++` line away from its list.
          android = pkgs.lib.concatLists [
            [
              (exportInDevShell "ANDROID_HOME" "${androidSdk}/libexec/android-sdk")
              # The Android Gradle plugin refuses to build when this names another SDK, and GitHub's runners set it to their own.
              (exportInDevShell "ANDROID_SDK_ROOT" "${androidSdk}/libexec/android-sdk")
              # The JDK's own hook keeps a JAVA_HOME that is already set, and GitHub's runners set it to their own JDK.
              (exportInDevShell "JAVA_HOME" jdk.home)
              jdk
            ]
            # Carried over from devbox, where a tool on the Linux runners needed libstdc++ on the library path; macOS does not use LD_LIBRARY_PATH.
            (pkgs.lib.optionals pkgs.stdenv.hostPlatform.isLinux [
              (exportInDevShell "LD_LIBRARY_PATH" "${
                pkgs.lib.makeLibraryPath [ pkgs.stdenv.cc.cc.lib ]
              }\${LD_LIBRARY_PATH:+:$LD_LIBRARY_PATH}")
            ])
          ];
          # keep-sorted end
          default = [
            treefmt.config.build.wrapper
          ]
          ++ actions
          ++ android
          ++ (with pkgs; [
            # keep-sorted start
            gojq
            mado
            moreutils
            renovate
            # keep-sorted end
          ]);
        };
      in
      {
        # keep-sorted start block=yes
        apps.version-up = {
          type = "app";
          program = pkgs.lib.getExe (
            pkgs.writeShellApplication {
              name = "version-up";
              runtimeInputs = with pkgs; [
                gojq
                moreutils
              ];
              text = ''
                gojq '.versionCode += 1' version.json | sponge version.json
              '';
            }
          );
          meta.description = "Increment versionCode in version.json";
        };
        checks = {
          # keep-sorted start
          actions =
            pkgs.runCommand "check-actions"
              {
                buildInputs = with pkgs; [
                  actionlint
                  ghalint
                  zizmor
                ];
                src = self;
              }
              ''
                cd $src
                # The sandboxed source has no .git, so actionlint cannot discover its config by itself.
                actionlint -config-file .github/actionlint.yaml .github/**/*.{yaml,yml}
                ghalint run
                zizmor .github/workflows .github/actions
                touch $out
              '';
          formatting = treefmt.config.build.check self;
          pre-commit = pre-commit-check;
          renovate =
            pkgs.runCommand "validate-renovate-config"
              {
                buildInputs = with pkgs; [
                  renovate
                ];
                src = self;
              }
              ''
                cd $src
                renovate-config-validator --strict renovate.json5
                touch $out
              '';
          # keep-sorted end
        };
        devShells = pkgs.lib.pipe devPackages [
          (pkgs.lib.attrsets.mapAttrs (
            name: buildInputs:
            pkgs.mkShell {
              buildInputs = buildInputs ++ pre-commit-check.enabledPackages;
              inherit (pre-commit-check) shellHook;
            }
          ))
        ];
        formatter = treefmt.config.build.wrapper;
        # keep-sorted end
      }
    );
}
