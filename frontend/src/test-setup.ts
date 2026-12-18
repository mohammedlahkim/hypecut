// jsdom has no canvas: give every canvas a "no context" answer instead of a "not implemented" error.
// Specs that need to see drawing calls replace getContext with their own fake.
HTMLCanvasElement.prototype.getContext = (() => null) as typeof HTMLCanvasElement.prototype.getContext;
