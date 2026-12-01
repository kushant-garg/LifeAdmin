package com.lifeadmin.ui;

import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Dialog;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.prefs.Preferences;

/**
 * The app's design system: a calm, Windows 11 style look. It is written in
 * Java and handed to JavaFX as an in-memory stylesheet. Colours are defined
 * once as named tokens on {@code .root}; dark mode swaps them by adding the
 * {@code dark} style class.
 */
public final class Styles {

    private static final String CSS = """
            /* ================= colour tokens: light ================= */
            .root {
                -bg: #f3f3f3;
                -surface: #f9f9f9;
                -card: #ffffff;
                -fill: rgba(0, 0, 0, 0.045);
                -fill-hover: rgba(0, 0, 0, 0.075);
                -selected: rgba(0, 0, 0, 0.06);
                -border: #e5e5e5;
                -border-strong: #c8c8c8;
                -text: #1b1b1b;
                -text-2: #616161;
                -text-3: #9e9e9e;
                -accent: #3d6a99;
                -accent-hover: #345d87;
                -accent-soft: #e6edf4;
                -accent-text: #2f5680;
                -on-accent: #ffffff;
                -red: #a84b4f;
                -red-soft: #f6e8e8;
                -orange: #93651f;
                -orange-soft: #f6eedf;
                -green: #456e53;
                -green-soft: #e5efe7;

                -fx-base: -card;
                -fx-background: -bg;
                -fx-control-inner-background: -card;
                -fx-accent: -accent;
                -fx-focus-color: -accent;
                -fx-faint-focus-color: transparent;
                -fx-text-base-color: -text;
                -fx-text-background-color: -text;
                -fx-selection-bar: -accent;
                -fx-selection-bar-non-focused: -accent-soft;

                -fx-font-family: "Segoe UI Variable Text", "Segoe UI", sans-serif;
                -fx-font-size: 13.5px;
                -fx-background-color: -bg;
            }

            /* ================= colour tokens: dark ================= */
            .root.dark {
                -bg: #202020;
                -surface: #272727;
                -card: #2c2c2c;
                -fill: rgba(255, 255, 255, 0.06);
                -fill-hover: rgba(255, 255, 255, 0.09);
                -selected: rgba(255, 255, 255, 0.07);
                -border: #383838;
                -border-strong: #555555;
                -text: #ececec;
                -text-2: #a8a8a8;
                -text-3: #707070;
                -accent: #8fb3d9;
                -accent-hover: #a3c1e1;
                -accent-soft: #2c3845;
                -accent-text: #a9c6e4;
                -on-accent: #1b1b1b;
                -red: #d99a9c;
                -red-soft: #3d2c2d;
                -orange: #d9b47a;
                -orange-soft: #3b3326;
                -green: #9cc4a8;
                -green-soft: #2a3a2f;
            }

            .label { -fx-text-fill: -text; }

            /* ================= icons ================= */
            .icon {
                -fx-fill: transparent;
                -fx-stroke: -text-2;
                -fx-stroke-width: 1.8;
                -fx-stroke-line-cap: round;
                -fx-stroke-line-join: round;
            }

            /* ================= text styles ================= */
            .page-title {
                -fx-font-family: "Segoe UI Variable Display", "Segoe UI", sans-serif;
                -fx-font-size: 28px;
                -fx-font-weight: 600;
            }
            .page-subtitle { -fx-text-fill: -text-2; -fx-font-size: 13.5px; }
            .section-title { -fx-font-size: 14px; -fx-font-weight: 600; }
            .muted { -fx-text-fill: -text-2; }
            .small { -fx-font-size: 12px; }
            .region-hint { -fx-text-fill: -accent-text; }
            .brand-name { -fx-font-size: 15px; -fx-font-weight: 600; }

            /* ================= window layout ================= */
            .sidebar { -fx-background-color: -bg; -fx-padding: 14 8 12 8; -fx-spacing: 2; }
            .content-area {
                -fx-background-color: -surface;
                -fx-background-radius: 8 0 0 0;
                -fx-border-color: -border;
                -fx-border-width: 1 0 0 1;
                -fx-border-radius: 8 0 0 0;
                -fx-padding: 22 24 20 24;
                -fx-spacing: 16;
            }

            /* sidebar navigation, like Windows Settings */
            .nav-item {
                -fx-background-color: transparent;
                -fx-background-radius: 5;
                -fx-padding: 8 10 8 0;
                -fx-cursor: hand;
            }
            .nav-item:hover { -fx-background-color: -fill; }
            .nav-item:selected { -fx-background-color: -selected; }
            .nav-item:selected:hover { -fx-background-color: -fill-hover; }
            .nav-indicator { -fx-background-radius: 3; -fx-min-width: 3; -fx-max-width: 3; -fx-min-height: 16; -fx-max-height: 16; }
            .nav-item:selected .nav-indicator { -fx-background-color: -accent; }
            .nav-item .nav-label { -fx-font-size: 13.5px; }
            .nav-item:selected .nav-label { -fx-font-weight: 600; }
            .nav-count { -fx-text-fill: -text-2; -fx-font-size: 12.5px; }
            .nav-divider { -fx-background-color: -border; -fx-min-height: 1; -fx-max-height: 1; }

            /* ================= cards ================= */
            .card {
                -fx-background-color: -card;
                -fx-background-radius: 8;
                -fx-border-color: -border;
                -fx-border-radius: 8;
            }
            .stat-card { -fx-padding: 12 14 12 14; -fx-spacing: 12; -fx-cursor: hand; }
            .stat-card:hover { -fx-background-color: -fill-hover, -card; -fx-background-insets: 0, 1; }
            .stat-number { -fx-font-size: 22px; -fx-font-weight: 600; }
            .stat-label { -fx-text-fill: -text-2; -fx-font-size: 12px; }
            .tile { -fx-background-radius: 6; -fx-min-width: 32; -fx-min-height: 32; -fx-max-width: 32; -fx-max-height: 32; }
            .tile-red { -fx-background-color: -red-soft; }
            .tile-red .icon { -fx-stroke: -red; }
            .tile-orange { -fx-background-color: -orange-soft; }
            .tile-orange .icon { -fx-stroke: -orange; }
            .tile-blue { -fx-background-color: -accent-soft; }
            .tile-blue .icon { -fx-stroke: -accent-text; }
            .tile-green { -fx-background-color: -green-soft; }
            .tile-green .icon { -fx-stroke: -green; }

            /* ================= buttons (Windows style) ================= */
            .button {
                -fx-background-color: -border, -card;
                -fx-background-insets: 0, 1;
                -fx-background-radius: 5, 4;
                -fx-text-fill: -text;
                -fx-padding: 6 14 6 14;
                -fx-cursor: hand;
                -fx-graphic-text-gap: 7;
            }
            .button:hover { -fx-background-color: -border, -fill-hover, -card; -fx-background-insets: 0, 1, 1; }
            .button:pressed { -fx-opacity: 0.75; }
            .button:disabled { -fx-opacity: 0.4; }
            .button:focused { -fx-background-color: -accent, -card; -fx-background-insets: 0, 1.5; }

            .button.primary, .button.primary-button, .dialog-pane .button:default {
                -fx-background-color: -accent;
                -fx-background-insets: 0;
                -fx-background-radius: 5;
                -fx-text-fill: -on-accent;
                -fx-font-weight: 600;
            }
            .button.primary:hover, .button.primary-button:hover, .dialog-pane .button:default:hover {
                -fx-background-color: -accent-hover;
            }
            .button.primary:focused, .dialog-pane .button:default:focused {
                -fx-background-color: -text, -accent; -fx-background-insets: 0, 1.5;
            }
            .button.primary .icon, .button.primary-button .icon { -fx-stroke: -on-accent; }
            .button.danger { -fx-text-fill: -red; }
            .button.danger .icon { -fx-stroke: -red; }
            .button.quiet { -fx-background-color: transparent; -fx-padding: 5 8 5 8; }
            .button.quiet:hover { -fx-background-color: -fill; }
            .button.wide { -fx-max-width: infinity; }

            /* round tick on each chore, like Microsoft To Do */
            .check {
                -fx-background-color: -text-3, -card;
                -fx-background-insets: 0, 1.5;
                -fx-background-radius: 999;
                -fx-padding: 0;
                -fx-min-width: 20; -fx-min-height: 20; -fx-max-width: 20; -fx-max-height: 20;
            }
            .check:hover { -fx-background-color: -accent, -card; }
            .check .icon { -fx-stroke: transparent; -fx-stroke-width: 2.6; }
            .check:hover .icon { -fx-stroke: -accent; }
            .check.done { -fx-background-color: -green; -fx-background-insets: 0; }
            .check.done .icon { -fx-stroke: -card; }

            /* ================= inputs (Windows style: underline shows focus) ================= */
            .text-field, .text-area, .combo-box-base {
                -fx-background-color: -card;
                -fx-background-radius: 5;
                -fx-background-insets: 0;
                -fx-border-color: -border -border -border-strong -border;
                -fx-border-width: 1 1 1.5 1;
                -fx-border-radius: 5;
                -fx-text-fill: -text;
                -fx-prompt-text-fill: -text-3;
                -fx-highlight-fill: -accent;
                -fx-highlight-text-fill: -on-accent;
            }
            .text-field { -fx-padding: 6 10 6 10; }
            .text-field:focused, .text-area:focused, .combo-box-base:focused, .combo-box-base:showing {
                -fx-border-color: -border -border -accent -border;
                -fx-border-width: 1 1 2 1;
            }
            .search-box { -fx-padding: 6 10 6 32; }
            .search-icon { -fx-translate-x: 10; }
            .text-area .content { -fx-background-color: transparent; -fx-padding: 6 8 6 8; }
            .text-area .scroll-pane, .text-area .scroll-pane .viewport { -fx-background-color: transparent; }
            .combo-box-base > .text-field { -fx-border-width: 0; -fx-background-color: transparent; }
            .combo-box-base > .arrow-button, .date-picker > .arrow-button { -fx-background-color: transparent; -fx-padding: 0 10 0 6; }
            .combo-box-base > .arrow-button > .arrow, .date-picker > .arrow-button > .arrow { -fx-background-color: -text-2; }
            .combo-box .list-cell { -fx-text-fill: -text; -fx-background-color: transparent; -fx-padding: 5 10 5 10; }

            /* popups: combo lists, menus, calendar */
            .combo-box-popup > .list-view, .context-menu {
                -fx-background-color: -card;
                -fx-background-radius: 8;
                -fx-border-color: -border;
                -fx-border-radius: 8;
                -fx-padding: 4;
                -fx-effect: dropshadow(gaussian, rgba(0,0,0,0.14), 16, 0, 0, 6);
            }
            .combo-box-popup > .list-view > .virtual-flow > .clipped-container > .sheet > .list-cell {
                -fx-background-color: transparent; -fx-background-radius: 5; -fx-padding: 6 10 6 10; -fx-text-fill: -text;
            }
            .combo-box-popup > .list-view > .virtual-flow > .clipped-container > .sheet > .list-cell:hover,
            .combo-box-popup > .list-view > .virtual-flow > .clipped-container > .sheet > .list-cell:selected {
                -fx-background-color: -selected; -fx-text-fill: -text;
            }
            .menu-item { -fx-background-radius: 5; -fx-padding: 6 12 6 12; }
            .menu-item .label { -fx-text-fill: -text; }
            .menu-item:focused { -fx-background-color: -selected; }

            .date-picker-popup {
                -fx-background-color: -card;
                -fx-background-radius: 8;
                -fx-border-color: -border;
                -fx-border-radius: 8;
                -fx-effect: dropshadow(gaussian, rgba(0,0,0,0.14), 16, 0, 0, 6);
            }
            .date-picker-popup > .month-year-pane { -fx-background-color: transparent; -fx-padding: 10 8 6 8; }
            .date-picker-popup .spinner-label { -fx-text-fill: -text; -fx-font-weight: 600; }
            .date-picker-popup .spinner .button { -fx-background-color: transparent; }
            .date-picker-popup .spinner .button .left-arrow,
            .date-picker-popup .spinner .button .right-arrow { -fx-background-color: -text-2; }
            .date-picker-popup > .calendar-grid { -fx-background-color: transparent; -fx-padding: 4 8 10 8; }
            .date-picker-popup .day-name-cell { -fx-text-fill: -text-3; -fx-font-size: 11px; -fx-background-color: transparent; }
            .date-picker-popup .date-cell { -fx-background-color: transparent; -fx-background-radius: 999; -fx-text-fill: -text; -fx-padding: 6; }
            .date-picker-popup .date-cell:hover { -fx-background-color: -fill-hover; }
            .date-picker-popup .date-cell.previous-month, .date-picker-popup .date-cell.next-month { -fx-text-fill: -text-3; }
            .date-picker-popup .date-cell.today { -fx-text-fill: -accent-text; -fx-font-weight: 600; }
            .date-picker-popup .date-cell.selected, .date-picker-popup .date-cell:focused {
                -fx-background-color: -accent; -fx-text-fill: -on-accent;
            }

            /* ================= chore table ================= */
            .table-view { -fx-background-color: transparent; -fx-padding: 0; -fx-table-cell-border-color: transparent; }
            .table-view:focused { -fx-background-color: transparent; }
            .table-view .column-header-background, .table-view .column-header-background .filler { -fx-background-color: transparent; }
            .table-view .column-header {
                -fx-background-color: transparent;
                -fx-border-color: transparent transparent -border transparent;
                -fx-pref-height: 34;
            }
            .table-view .column-header .label { -fx-text-fill: -text-2; -fx-font-size: 12px; -fx-alignment: center-left; -fx-padding: 0 0 0 12; }
            .table-view .table-row-cell {
                -fx-background-color: -border, -card;
                -fx-background-insets: 0, 0 0 1 0;
                -fx-cell-size: 58;
                -fx-padding: 0;
            }
            .table-view .table-row-cell:empty { -fx-background-color: -card; }
            .table-view .table-row-cell:filled:hover { -fx-background-color: -border, -card, -fill; -fx-background-insets: 0, 0 0 1 0, 0 0 1 0; }
            .table-view .table-row-cell:filled:selected { -fx-background-color: -border, -card, -accent-soft; -fx-background-insets: 0, 0 0 1 0, 0 0 1 0; }
            .table-view .table-cell { -fx-padding: 0 12 0 12; -fx-alignment: center-left; -fx-text-fill: -text; -fx-border-color: transparent; }
            .table-view .table-row-cell:selected .table-cell { -fx-text-fill: -text; }
            .table-view > .virtual-flow > .corner { -fx-background-color: transparent; }
            .table-view .placeholder { -fx-background-color: -card; }

            .chore-title { -fx-font-size: 13.5px; -fx-font-weight: 600; }
            .chore-title.completed { -fx-text-fill: -text-3; -fx-strikethrough: true; }
            .chore-meta { -fx-text-fill: -text-2; -fx-font-size: 12px; }
            .chore-meta .icon { -fx-stroke: -text-3; }
            .when { -fx-font-size: 12px; -fx-text-fill: -text-2; }
            .when.overdue { -fx-text-fill: -red; }
            .when.soon { -fx-text-fill: -orange; }
            .when.done { -fx-text-fill: -green; }

            .pill { -fx-background-radius: 4; -fx-padding: 2 8 2 8; -fx-font-size: 11.5px; -fx-font-weight: 600; }
            .pill-pending { -fx-background-color: -fill; -fx-text-fill: -text-2; }
            .pill-progress { -fx-background-color: -accent-soft; -fx-text-fill: -accent-text; }
            .pill-done { -fx-background-color: -green-soft; -fx-text-fill: -green; }
            .pill-overdue { -fx-background-color: -red-soft; -fx-text-fill: -red; }
            .pill-soon { -fx-background-color: -orange-soft; -fx-text-fill: -orange; }
            .pill-neutral { -fx-background-color: -fill; -fx-text-fill: -text; }

            /* ================= details panel ================= */
            .details { -fx-padding: 18; -fx-spacing: 12; }
            .details-title { -fx-font-size: 18px; -fx-font-weight: 600; }
            .info-key { -fx-text-fill: -text-2; -fx-min-width: 62; }
            .notes { -fx-background-color: -fill; -fx-background-radius: 5; -fx-padding: 8 10 8 10; }
            .divider { -fx-background-color: -border; -fx-min-height: 1; -fx-max-height: 1; }
            .empty-title { -fx-font-size: 15px; -fx-font-weight: 600; }
            .empty-icon .icon { -fx-stroke: -text-3; -fx-stroke-width: 1.4; }

            /* ================= drag and drop ================= */
            .drop-zone {
                -fx-background-color: -fill;
                -fx-background-radius: 6;
                -fx-border-color: -text-3;
                -fx-border-style: segments(6, 4);
                -fx-border-width: 1.5;
                -fx-border-radius: 6;
                -fx-padding: 12;
            }
            .drop-zone .icon { -fx-stroke: -accent; }
            .drop-zone.over { -fx-background-color: -accent-soft; -fx-border-color: -accent; }
            .drop-zone.bad { -fx-background-color: -red-soft; -fx-border-color: -red; }
            .drop-zone.bad .icon { -fx-stroke: -red; }
            .drop-zone.ok { -fx-background-color: -green-soft; -fx-border-color: -green; -fx-border-style: solid; }
            .drop-zone.ok .icon { -fx-stroke: -green; }
            .drop-title { -fx-font-weight: 600; }
            .drop-overlay {
                -fx-background-color: rgba(61, 106, 153, 0.10);
                -fx-border-color: -accent;
                -fx-border-width: 2;
                -fx-border-style: segments(10, 6);
                -fx-border-insets: 10;
                -fx-border-radius: 10;
            }
            .drop-overlay.bad { -fx-background-color: rgba(168, 75, 79, 0.10); -fx-border-color: -red; }
            .drop-toast {
                -fx-background-color: -card;
                -fx-background-radius: 8;
                -fx-border-color: -border;
                -fx-border-radius: 8;
                -fx-padding: 14 20 14 20;
                -fx-spacing: 10;
                -fx-effect: dropshadow(gaussian, rgba(0,0,0,0.16), 20, 0, 0, 6);
            }

            /* ================= lists ================= */
            .list-view { -fx-background-color: transparent; -fx-background-insets: 0; -fx-padding: 0; }
            .list-view .list-cell { -fx-background-color: transparent; -fx-background-radius: 5; -fx-text-fill: -text; -fx-padding: 6 8 6 8; }
            .list-view .list-cell:filled:hover { -fx-background-color: -fill; }
            .list-view .list-cell:filled:selected { -fx-background-color: -selected; }
            .list-view .list-cell:filled:selected .label { -fx-text-fill: -text; }
            .list-view .placeholder .label { -fx-text-fill: -text-3; }
            .boxed-list {
                -fx-background-color: -card;
                -fx-background-radius: 5;
                -fx-border-color: -border;
                -fx-border-radius: 5;
                -fx-padding: 3;
            }

            /* ================= scroll bars (thin, Windows 11 style) ================= */
            .scroll-pane, .scroll-pane > .viewport { -fx-background-color: transparent; -fx-background-insets: 0; }
            .scroll-pane > .corner { -fx-background-color: transparent; }
            .scroll-bar { -fx-background-color: transparent; }
            .scroll-bar:vertical { -fx-pref-width: 10; }
            .scroll-bar:horizontal { -fx-pref-height: 10; }
            .scroll-bar .track, .scroll-bar .track-background { -fx-background-color: transparent; }
            .scroll-bar .thumb { -fx-background-color: rgba(128,128,128,0.40); -fx-background-radius: 8; -fx-background-insets: 3; }
            .scroll-bar .thumb:hover { -fx-background-color: rgba(128,128,128,0.60); -fx-background-insets: 2; }
            .scroll-bar .increment-button, .scroll-bar .decrement-button { -fx-padding: 0; -fx-background-color: transparent; }
            .scroll-bar .increment-arrow, .scroll-bar .decrement-arrow { -fx-shape: " "; -fx-padding: 0; }

            /* ================= dialogs ================= */
            .dialog-pane { -fx-background-color: -surface; -fx-padding: 0; }
            .dialog-pane > .header-panel { -fx-background-color: -surface; -fx-padding: 20 24 4 24; -fx-border-width: 0; }
            .dialog-pane > .header-panel .label { -fx-font-size: 19px; -fx-font-weight: 600; -fx-text-fill: -text; }
            .dialog-pane > .content { -fx-padding: 12 24 12 24; }
            .dialog-pane > .content.label { -fx-text-fill: -text; -fx-line-spacing: 3; }
            .dialog-pane > .button-bar {
                -fx-background-color: -bg;
                -fx-border-color: -border transparent transparent transparent;
            }
            .dialog-pane > .button-bar > .container { -fx-padding: 14 24 14 24; }
            .dialog-pane > .button-bar .button { -fx-min-width: 96; }
            .form-label { -fx-text-fill: -text-2; -fx-font-size: 12.5px; }
            .separator .line { -fx-border-color: -border; -fx-border-width: 1 0 0 0; }
            .scan-preview { -fx-background-color: -fill; -fx-background-radius: 8; -fx-border-color: -border; -fx-border-radius: 8; }
            .step-number {
                -fx-background-color: -accent; -fx-background-radius: 999; -fx-text-fill: -on-accent;
                -fx-font-weight: 600; -fx-font-size: 11px; -fx-alignment: center;
                -fx-min-width: 20; -fx-min-height: 20; -fx-max-width: 20; -fx-max-height: 20;
            }
            .progress-indicator > .determinate-indicator > .indicator, .progress-indicator > .spinner { -fx-background-color: -accent; }
            .progress-bar > .track { -fx-background-color: -fill; -fx-background-insets: 0; -fx-background-radius: 4; }
            .progress-bar > .bar { -fx-background-color: -accent; -fx-background-insets: 0; -fx-background-radius: 4; -fx-padding: 3; }

            /* ================= dark mode switch (Windows toggle) ================= */
            .switch-track {
                -fx-background-color: transparent;
                -fx-border-color: -text-2;
                -fx-border-radius: 999;
                -fx-background-radius: 999;
                -fx-min-width: 38; -fx-min-height: 20; -fx-max-width: 38; -fx-max-height: 20;
                -fx-cursor: hand;
            }
            .switch-knob { -fx-background-color: -text-2; -fx-background-radius: 999; -fx-min-width: 10; -fx-min-height: 10; -fx-max-width: 10; -fx-max-height: 10; }
            .switch-track.on { -fx-background-color: -accent; -fx-border-color: -accent; }
            .switch-track.on .switch-knob { -fx-background-color: -on-accent; }

            /* ================= login and sign-up ================= */
            .auth-brand { -fx-background-color: -bg; -fx-padding: 40 32 40 36; -fx-spacing: 18; }
            .auth-brand-title { -fx-font-size: 22px; -fx-font-weight: 600; }
            .auth-brand-text { -fx-text-fill: -text-2; -fx-font-size: 14px; }
            .auth-feature { -fx-text-fill: -text-2; }
            .auth-feature .icon { -fx-stroke: -accent; }
            .auth-panel {
                -fx-background-color: -surface;
                -fx-background-radius: 8 0 0 0;
                -fx-border-color: -border;
                -fx-border-width: 1 0 0 1;
                -fx-border-radius: 8 0 0 0;
            }
            .auth-form { -fx-spacing: 4; -fx-max-width: 340; -fx-pref-width: 340; }
            .auth-title { -fx-font-family: "Segoe UI Variable Display", "Segoe UI", sans-serif; -fx-font-size: 26px; -fx-font-weight: 600; }
            .step-label { -fx-text-fill: -text-2; -fx-font-size: 12px; }
            .progress-seg { -fx-background-color: -border; -fx-background-radius: 2; -fx-min-height: 4; -fx-max-height: 4; }
            .progress-seg.on { -fx-background-color: -accent; }
            .note { -fx-background-radius: 5; -fx-padding: 7 10 7 10; -fx-graphic-text-gap: 7; -fx-wrap-text: true; }
            .note.error { -fx-background-color: -red-soft; -fx-text-fill: -red; }
            .note.error .icon { -fx-stroke: -red; }
            .note.success { -fx-background-color: -green-soft; -fx-text-fill: -green; }
            .note.success .icon { -fx-stroke: -green; }
            .note.dev, .note.warn { -fx-background-color: -orange-soft; -fx-text-fill: -orange; }
            .note.dev .icon, .note.warn .icon { -fx-stroke: -orange; }
            .note.info { -fx-background-color: -fill; -fx-text-fill: -text-2; }
            .note.info .icon { -fx-stroke: -text-2; }

            /* profile page */
            .profile-card { -fx-padding: 18; -fx-spacing: 4; }
            .photo-circle { -fx-background-color: -accent-soft; -fx-background-radius: 999; -fx-cursor: hand; }
            .photo-circle .icon { -fx-stroke: -accent-text; -fx-stroke-width: 1.6; }
            .id-thumb { -fx-background-color: -fill; -fx-background-radius: 6; -fx-border-color: -border; -fx-border-radius: 6; -fx-cursor: hand; }
            .read-only { -fx-background-color: -fill; -fx-border-color: transparent; -fx-text-fill: -text-2; -fx-opacity: 1; }
            .nav-lock .icon { -fx-stroke: -text-3; }
            .code-box {
                -fx-font-size: 20px; -fx-alignment: center; -fx-padding: 6 0 6 0;
                -fx-pref-width: 46; -fx-min-width: 46; -fx-max-width: 46;
            }
            .hyperlink { -fx-text-fill: -accent-text; -fx-border-color: transparent; -fx-padding: 0; -fx-underline: false; }
            .hyperlink:hover { -fx-underline: true; }
            .hyperlink:visited { -fx-text-fill: -accent-text; }
            .hyperlink:disabled { -fx-text-fill: -text-3; -fx-opacity: 1; }
            .rule { -fx-text-fill: -text-3; -fx-font-size: 12px; -fx-graphic-text-gap: 6; }
            .rule .icon { -fx-stroke: -text-3; }
            .rule.ok { -fx-text-fill: -green; }
            .rule.ok .icon { -fx-stroke: -green; }
            .eye-button { -fx-background-color: transparent; -fx-padding: 4 8 4 8; -fx-cursor: hand; }
            .eye-button:hover { -fx-background-color: -fill; }
            .button .progress-indicator { -fx-progress-color: -text; }
            .button.primary .progress-indicator { -fx-progress-color: -on-accent; }

            /* account area at the bottom of the sidebar */
            .avatar {
                -fx-background-color: -accent-soft; -fx-background-radius: 999; -fx-text-fill: -accent-text;
                -fx-font-weight: 600; -fx-font-size: 12px; -fx-alignment: center;
                -fx-min-width: 32; -fx-min-height: 32; -fx-max-width: 32; -fx-max-height: 32;
            }
            .account-name { -fx-font-size: 12.5px; -fx-font-weight: 600; }
            .account-sub { -fx-font-size: 11.5px; -fx-text-fill: -text-2; }
            .placeholder-card { -fx-padding: 36; -fx-spacing: 10; }

            /* authority scan screen */
            .camera-box { -fx-background-color: #1e1e1e; -fx-background-radius: 8; }
            .camera-box .label { -fx-text-fill: #c8c8c8; }
            .camera-box .icon { -fx-stroke: #8a8a8a; }
            .result-banner { -fx-background-radius: 8; -fx-padding: 16 18 16 18; -fx-spacing: 14; }
            .result-banner .result-title { -fx-font-size: 26px; -fx-font-weight: 700; }
            .result-banner.valid { -fx-background-color: -green-soft; }
            .result-banner.valid .result-title, .result-banner.valid .label { -fx-text-fill: -green; }
            .result-banner.valid .icon { -fx-stroke: -green; -fx-stroke-width: 2.4; }
            .result-banner.invalid { -fx-background-color: -red-soft; }
            .result-banner.invalid .result-title, .result-banner.invalid .label { -fx-text-fill: -red; }
            .result-banner.invalid .icon { -fx-stroke: -red; -fx-stroke-width: 2.4; }
            .student-name { -fx-font-size: 20px; -fx-font-weight: 600; }
            .big-photo { -fx-background-color: -accent-soft; -fx-background-radius: 999; }
            .big-photo .icon { -fx-stroke: -accent-text; -fx-stroke-width: 1.4; }

            .tooltip { -fx-background-color: -card; -fx-text-fill: -text; -fx-background-radius: 5; -fx-font-size: 12px; -fx-padding: 5 8 5 8;
                       -fx-effect: dropshadow(gaussian, rgba(0,0,0,0.14), 8, 0, 0, 2); }
            """;

    private static final String STYLESHEET =
            "data:text/css;base64," + Base64.getEncoder().encodeToString(CSS.getBytes(StandardCharsets.UTF_8));

    private static final Preferences PREFS = Preferences.userNodeForPackage(Styles.class);
    private static boolean dark = PREFS.getBoolean("darkMode", false);

    private Styles() {
    }

    /** Styles a whole window. */
    public static void apply(Scene scene) {
        scene.getStylesheets().add(STYLESHEET);
        applyTheme(scene.getRoot());
    }

    /** Dialogs and alerts open in their own window, so they need the stylesheet too. */
    public static void apply(Dialog<?> dialog) {
        dialog.getDialogPane().getStylesheets().add(STYLESHEET);
        applyTheme(dialog.getDialogPane());
    }

    public static boolean isDark() {
        return dark;
    }

    /** Switches light/dark mode for {@code scene} and remembers the choice for next time. */
    public static void setDark(boolean on, Scene scene) {
        dark = on;
        PREFS.putBoolean("darkMode", on);
        applyTheme(scene.getRoot());
    }

    /** Applies the current light/dark mode to a new screen's root. */
    public static void applyTheme(Parent root) {
        root.getStyleClass().remove("dark");
        if (dark) {
            root.getStyleClass().add("dark");
        }
    }
}
