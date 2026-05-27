build:
	./gradlew build

build-appimage:
	./scripts/build_appimage.sh

.PHONY: build build-appimage
