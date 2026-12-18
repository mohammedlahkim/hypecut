import { HYPE_LEVEL_COLOR, hypeLevel } from './hype-level';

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

  it('colours the levels from cold blue to acid lime at the peak', () => {
    expect(HYPE_LEVEL_COLOR).toEqual({ calm: '#7383ff', rising: '#22e1ff', high: '#c06bff', viral: '#c6ff3d' });
  });
});
