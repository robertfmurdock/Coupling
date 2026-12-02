for (const [name, value] of Object.entries(require('../deploy/config.local.json'))) {
    process.env[name] ??= value;
}

require('../build/executable/app.js');
