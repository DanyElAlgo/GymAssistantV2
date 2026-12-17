/// The ROM rules version the ROM analyser measures with (ADR-0006, amended). The native analysis
/// loads `assets/rules/rom_v<version>.json`.
///
/// It is separate from the training rules' `activeRulesVersion`: ROM is recalibrated against the
/// goniometer on its own schedule, and a ROM change must not change the version training results
/// are reported with. Changing it picks another shipped file; thresholds never live in code.
const activeRomRulesVersion = '0.1.0';
