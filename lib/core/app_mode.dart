/// 全局模式：今（白话）/ 古（雅称）。模块的名字和图标都按这个切。
enum AppMode { modern, classic }

extension AppModeLabel on AppMode {
  String get label => this == AppMode.modern ? '今' : '古';
}
