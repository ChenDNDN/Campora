import 'package:campus_assistant_flutter/main.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  testWidgets('renders the Flutter preview home screen', (tester) async {
    await tester.pumpWidget(const CampusAssistantApp());

    expect(find.text('今天想先处理什么？'), findsOneWidget);
    expect(find.text('常用功能'), findsOneWidget);
    expect(find.text('Flutter 预览版 · 尚未连接实时校园数据'), findsOneWidget);
  });

  testWidgets('opens the navigation panel', (tester) async {
    await tester.pumpWidget(const CampusAssistantApp());

    await tester.tap(find.byTooltip('打开菜单'));
    await tester.pumpAndSettle();

    expect(find.text('校园学习与生活助手'), findsOneWidget);
    expect(find.text('课程表'), findsOneWidget);
    expect(find.text('设置'), findsOneWidget);
  });
}
