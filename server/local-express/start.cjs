for (const [name, value] of Object.entries(require('../deploy/config.local.json'))) {
    process.env[name] ??= value;
}

process.env.COUPLING_LOCAL_EXPRESS = 'true';
require('../build/executable/app.js');
