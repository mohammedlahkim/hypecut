import { hypeLevel } from './hype-level';

describe('hypeLevel', () => {
  it('maps scores to the 4 levels', () => {
    expect(hypeLevel(0)).toBe('calm');
    expect(hypeLevel(24)).toBe('calm');
    expect(hypeLevel(25)).toBe('rising');
    expect(hypeLevel(49)).toBe('rising');
    expect(hypeLevel(50)).toBe('high'); // backend highlight threshold
    expect(hypeLevel(74)).toBe('high');
    expect(hypeLevel(75)).toBe('viral');
    expect(hypeLevel(100)).toBe('viral');
  });
});
