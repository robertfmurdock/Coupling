for (const [name, value] of Object.entries(require('../deploy/config.local.json'))) {
    process.env[name] ??= value;
}

const { createApplication } = require('../build/executable/app.js');
require('./build/adapter/adapter.cjs').start(createApplication);
