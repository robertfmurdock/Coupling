import fs from "fs";

export function configure(config) {
    const downloadDirectory = process.env.COUPLING_E2E_DOWNLOAD_DIR;
    if (!downloadDirectory) {
        return config;
    }

    fs.mkdirSync(downloadDirectory, { recursive: true });
    config.capabilities.forEach((capability) => {
        const chromeOptions = capability["goog:chromeOptions"] ?? {};
        chromeOptions.prefs = {
            ...chromeOptions.prefs,
            "download.default_directory": downloadDirectory,
            "download.prompt_for_download": false,
            "download.directory_upgrade": true,
        };
        capability["goog:chromeOptions"] = chromeOptions;
    });

    return config;
}
