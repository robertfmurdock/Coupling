const path = require('path');

const resourcesPath = path.resolve(__dirname, 'build/processedResources/js/main');
const config = {
    mode: "development",
    entry: "Coupling-server",
    output: {
        path: path.resolve(__dirname, 'build/webpack-output'),
        filename: 'app.js',
        clean: true,
        libraryTarget: 'commonjs'
    },
    node: {
        __filename: false,
        __dirname: false
    },
    target: 'node',
    externals: [],
    experiments: {
        typescript: false
    },
    resolve: {
        extensions: ['.js'],
        // Ktor's shared JS engine also supports outbound WebSockets. This server uses its HTTP client only.
        alias: { 'ws$': false },
        modules: [
            ...(`${process.env.NODE_PATH}`.split(":")),
            resourcesPath,
            path.resolve(__dirname, 'node_modules')
        ],
    },
    module: {
        rules: [
            {
                test: /\.graphqls$/i,
                use: 'raw-loader',
                include: resourcesPath,
            },
        ]
    },
    plugins: [],
    cache: true
};

module.exports = config;
