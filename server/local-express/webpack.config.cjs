const { DefinePlugin } = require('webpack');

module.exports = {
    mode: 'production',
    target: 'node',
    output: {
        filename: 'adapter.cjs',
        libraryTarget: 'commonjs2',
        clean: true,
    },
    // The stock Node image uses ws's JavaScript implementations.
    plugins: [new DefinePlugin({
        'process.env.WS_NO_BUFFER_UTIL': 'true',
        'process.env.WS_NO_UTF_8_VALIDATE': 'true',
    })],
};
