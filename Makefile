.DEFAULT_GOAL := help

.PHONY: help
help:
	@echo "Available targets:"
	@echo "  build                 Build desktop app"
	@echo "  build-clean           Clean and build desktop app"
	@echo "  run                   Run desktop app"
	@echo "  run-clean             Clean and run desktop app"
	@echo "  dist                  Create release distributable package"
	@echo "  dist-clean            Clean and create release distributable package"
	@echo "  build-appimage        Build AppImage package"
	@echo "  flatpak-deps          Install Flatpak GNOME SDK/Platform runtimes"
	@echo "  flatpak-build         Build Flatpak package"
	@echo "  flatpak-install       Build and install Flatpak locally"
	@echo "  flatpak-bundle        Build standalone Flatpak bundle"
	@echo "  flatpak-run           Run installed Flatpak app"
	@echo "  flatpak-uninstall     Uninstall local Flatpak app"
	@echo "  android-debug         Assemble Android debug APK"
	@echo "  android-debug-clean   Clean and assemble Android debug APK"
	@echo "  android-release       Assemble Android release APK"
	@echo "  android-release-clean Clean and assemble Android release APK"
	@echo "  test                  Run all unit tests"
	@echo "  test-desktop          Run desktop and shared unit tests"
	@echo "  lint                  Run ktlint checks"
	@echo "  format                Format Kotlin files with ktlint"
	@echo "  clean                 Clean Gradle build artifacts"
	@echo "  clean-all             Clean Gradle, AppImage dist, and Flatpak caches"

.PHONY: build build-clean run run-clean dist dist-clean
build:
	./gradlew :desktopApp:build

build-clean:
	./gradlew clean :desktopApp:build

run:
	./gradlew :desktopApp:run

run-clean:
	./gradlew clean :desktopApp:run

dist:
	./gradlew :desktopApp:createReleaseDistributable

dist-clean:
	./gradlew clean :desktopApp:createReleaseDistributable

.PHONY: flatpak-deps flatpak-build flatpak-install flatpak-bundle flatpak-run flatpak-uninstall
flatpak-deps:
	flatpak install --user -y flathub org.gnome.Platform//48 org.gnome.Sdk//48

flatpak-build:
	flatpak-builder --disable-rofiles-fuse --force-clean build/flatpak flatpak/com.metrolist.desktop.yaml

flatpak-install:
	flatpak-builder --disable-rofiles-fuse --force-clean --user --install build/flatpak flatpak/com.metrolist.desktop.yaml

flatpak-bundle:
	flatpak-builder --disable-rofiles-fuse --force-clean --repo=build/flatpak-repo build/flatpak flatpak/com.metrolist.desktop.yaml
	flatpak build-bundle build/flatpak-repo com.metrolist.desktop.flatpak com.metrolist.desktop

flatpak-run:
	flatpak run com.metrolist.desktop

flatpak-uninstall:
	flatpak uninstall --user -y com.metrolist.desktop

.PHONY: build-appimage
build-appimage:
	./scripts/build_appimage.sh

.PHONY: android-debug android-debug-clean android-release android-release-clean
android-debug:
	./gradlew :androidApp:assembleDebug

android-debug-clean:
	./gradlew clean :androidApp:assembleDebug

android-release:
	./gradlew :androidApp:assembleRelease

android-release-clean:
	./gradlew clean :androidApp:assembleRelease

.PHONY: test test-desktop lint format
test:
	./gradlew test

test-desktop:
	./gradlew :shared:desktopTest :desktopApp:test

lint:
	./gradlew ktlintCheck

format:
	./gradlew ktlintFormat

.PHONY: clean clean-all
clean:
	./gradlew clean

clean-all:
	./gradlew clean
	rm -rf build/ dist/ .flatpak-builder
