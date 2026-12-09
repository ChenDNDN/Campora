import 'dart:ui';

import 'package:material_ui/material_ui.dart';
import 'package:flutter/services.dart';

void main() {
  WidgetsFlutterBinding.ensureInitialized();
  SystemChrome.setEnabledSystemUIMode(SystemUiMode.edgeToEdge);
  runApp(const CampusAssistantApp());
}

const _ink = Color(0xFF242424);
const _lightCanvas = Color(0xFFF7F7F5);
const _darkCanvas = Color(0xFF171717);

ThemeData _campusTheme(Brightness brightness) {
  final dark = brightness == Brightness.dark;
  final scheme = ColorScheme.fromSeed(
    seedColor: const Color(0xFF606060),
    brightness: brightness,
  ).copyWith(
    primary: dark ? const Color(0xFFE8E8E8) : _ink,
    onPrimary: dark ? const Color(0xFF171717) : Colors.white,
    secondary: dark ? const Color(0xFFC4C4C0) : const Color(0xFF555550),
    surface: dark ? const Color(0xFF242424) : Colors.white,
    onSurface: dark ? const Color(0xFFF0F0EE) : _ink,
    surfaceContainerHighest:
        dark ? const Color(0xFF303030) : const Color(0xFFEFEFEC),
    outline: dark ? const Color(0xFF484848) : const Color(0xFFE1E1DD),
  );
  return ThemeData(
    useMaterial3: true,
    colorScheme: scheme,
    scaffoldBackgroundColor: dark ? _darkCanvas : _lightCanvas,
    dividerColor: scheme.outline.withValues(alpha: 0.55),
    splashFactory: InkSparkle.splashFactory,
    visualDensity: VisualDensity.standard,
  );
}

class CampusAssistantApp extends StatefulWidget {
  const CampusAssistantApp({super.key});

  @override
  State<CampusAssistantApp> createState() => _CampusAssistantAppState();
}

class _CampusAssistantAppState extends State<CampusAssistantApp> {
  ThemeMode _themeMode = ThemeMode.system;

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'Campus Assistant',
      debugShowCheckedModeBanner: false,
      theme: _campusTheme(Brightness.light),
      darkTheme: _campusTheme(Brightness.dark),
      themeMode: _themeMode,
      home: AssistantShell(
        themeMode: _themeMode,
        onThemeChanged: (mode) => setState(() => _themeMode = mode),
      ),
    );
  }
}

class _Destination {
  const _Destination(this.id, this.title, this.icon, this.description);

  final String id;
  final String title;
  final IconData icon;
  final String description;
}

const _destinations = <_Destination>[
  _Destination('home', '新对话', Icons.chat_bubble_outline, '校园智能助手'),
  _Destination('schedule', '课程表', Icons.calendar_month_outlined, '查看课程安排'),
  _Destination('grades', '成绩查询', Icons.school_outlined, '查看学期成绩'),
  _Destination('exams', '考试安排', Icons.event_note_outlined, '查看考试信息'),
  _Destination('assignments', '学校作业', Icons.assignment_outlined, '管理课程作业'),
  _Destination('rooms', '空闲教室', Icons.meeting_room_outlined, '查找自习空间'),
  _Destination('map', '校园地图', Icons.map_outlined, '查看校区位置'),
  _Destination('bus', '校际班车', Icons.directions_bus_outlined, '查看班车资料'),
  _Destination('services', '校园服务', Icons.grid_view_rounded, '常用校园入口'),
];

class _ChatMessage {
  const _ChatMessage(this.text, {required this.fromUser});

  final String text;
  final bool fromUser;
}

class AssistantShell extends StatefulWidget {
  const AssistantShell({
    required this.themeMode,
    required this.onThemeChanged,
    super.key,
  });

  final ThemeMode themeMode;
  final ValueChanged<ThemeMode> onThemeChanged;

  @override
  State<AssistantShell> createState() => _AssistantShellState();
}

class _AssistantShellState extends State<AssistantShell> {
  final _composerController = TextEditingController();
  final _chatController = ScrollController();
  final List<_ChatMessage> _messages = <_ChatMessage>[];

  String _page = 'home';
  String _campus = '沙河校区';
  bool _drawerOpen = false;
  bool _settingsOpen = false;

  @override
  void dispose() {
    _composerController.dispose();
    _chatController.dispose();
    super.dispose();
  }

  String get _pageTitle => _destinations
      .firstWhere(
        (item) => item.id == _page,
        orElse: () => _destinations.first,
      )
      .title;

  void _navigate(String id) {
    setState(() {
      _page = id;
      _drawerOpen = false;
    });
  }

  void _newChat() {
    setState(() {
      _page = 'home';
      _drawerOpen = false;
      _messages.clear();
      _composerController.clear();
    });
  }

  void _sendMessage([String? preset]) {
    final text = (preset ?? _composerController.text).trim();
    if (text.isEmpty) return;
    FocusManager.instance.primaryFocus?.unfocus();
    setState(() {
      _page = 'home';
      _messages.add(_ChatMessage(text, fromUser: true));
      _messages.add(
        const _ChatMessage(
          '我收到你的问题了。当前是 Flutter 预览版，界面和本地交互已经搭好，'
          '但还没有连接学校统一身份认证、教务系统或实时校园数据。'
          '你可以从左侧菜单打开对应功能页面查看预览。',
          fromUser: false,
        ),
      );
      _composerController.clear();
    });
    WidgetsBinding.instance.addPostFrameCallback((_) {
      if (_chatController.hasClients) {
        _chatController.animateTo(
          _chatController.position.maxScrollExtent,
          duration: const Duration(milliseconds: 260),
          curve: Curves.easeOutCubic,
        );
      }
    });
  }

  void _showPreviewNotice() {
    ScaffoldMessenger.of(context).showSnackBar(
      const SnackBar(
        content: Text('这是 Flutter 预览版，此功能尚未连接真实校园服务。'),
        behavior: SnackBarBehavior.floating,
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final drawerWidth = MediaQuery.sizeOf(context).width * 0.84;

    return PopScope(
      canPop: !_drawerOpen && !_settingsOpen && _page == 'home',
      onPopInvokedWithResult: (didPop, result) {
        if (didPop) return;
        setState(() {
          if (_settingsOpen) {
            _settingsOpen = false;
          } else if (_drawerOpen) {
            _drawerOpen = false;
          } else {
            _page = 'home';
          }
        });
      },
      child: Scaffold(
        resizeToAvoidBottomInset: true,
        body: Stack(
          children: <Widget>[
            Column(
              children: <Widget>[
                SafeArea(
                  bottom: false,
                  child: _TopBar(
                    title: _page == 'home' ? 'Campus Assistant' : _pageTitle,
                    onMenu: () => setState(() => _drawerOpen = true),
                    onNewChat: _newChat,
                  ),
                ),
                Expanded(
                  child: AnimatedSwitcher(
                    duration: const Duration(milliseconds: 220),
                    switchInCurve: Curves.easeOutCubic,
                    switchOutCurve: Curves.easeInCubic,
                    child: _page == 'home'
                        ? ChatHome(
                            key: const ValueKey<String>('chat-home'),
                            messages: _messages,
                            controller: _chatController,
                            onPrompt: _sendMessage,
                          )
                        : FeaturePage(
                            key: ValueKey<String>(_page),
                            destination: _destinations.firstWhere(
                              (item) => item.id == _page,
                            ),
                            campus: _campus,
                            onAction: _showPreviewNotice,
                            onOpenSettings: () =>
                                setState(() => _settingsOpen = true),
                          ),
                  ),
                ),
                if (_page == 'home')
                  SafeArea(
                    top: false,
                    child: _Composer(
                      controller: _composerController,
                      onSend: _sendMessage,
                      onAttach: _showPreviewNotice,
                    ),
                  ),
              ],
            ),
            Positioned.fill(
              child: IgnorePointer(
                ignoring: !_drawerOpen,
                child: AnimatedOpacity(
                  opacity: _drawerOpen ? 1 : 0,
                  duration: const Duration(milliseconds: 220),
                  child: GestureDetector(
                    behavior: HitTestBehavior.opaque,
                    onTap: () => _navigate('home'),
                    child: BackdropFilter(
                      filter: ImageFilter.blur(sigmaX: 12, sigmaY: 12),
                      child: ColoredBox(
                        color: Colors.black.withValues(alpha: 0.22),
                      ),
                    ),
                  ),
                ),
              ),
            ),
            AnimatedPositioned(
              duration: const Duration(milliseconds: 280),
              curve: Curves.easeOutCubic,
              left: _drawerOpen ? 0 : -drawerWidth,
              top: 0,
              bottom: 0,
              width: drawerWidth,
              child: IgnorePointer(
                ignoring: !_drawerOpen,
                child: _NavigationPanel(
                  onNavigate: _navigate,
                  onNewChat: _newChat,
                  onBlankTap: () => _navigate('home'),
                  onSettings: () => setState(() {
                    _drawerOpen = false;
                    _settingsOpen = true;
                  }),
                ),
              ),
            ),
            IgnorePointer(
              ignoring: !_settingsOpen,
              child: AnimatedSlide(
                offset: _settingsOpen ? Offset.zero : const Offset(1, 0),
                duration: const Duration(milliseconds: 290),
                curve: Curves.easeOutCubic,
                child: Material(
                  color: theme.colorScheme.surface,
                  child: SafeArea(
                    child: SettingsPage(
                      themeMode: widget.themeMode,
                      onThemeChanged: widget.onThemeChanged,
                      campus: _campus,
                      onCampusChanged: (value) =>
                          setState(() => _campus = value),
                      onBack: () => setState(() => _settingsOpen = false),
                      onPreviewAction: _showPreviewNotice,
                    ),
                  ),
                ),
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class _TopBar extends StatelessWidget {
  const _TopBar({
    required this.title,
    required this.onMenu,
    required this.onNewChat,
  });

  final String title;
  final VoidCallback onMenu;
  final VoidCallback onNewChat;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return Padding(
      padding: const EdgeInsets.fromLTRB(12, 8, 12, 8),
      child: SizedBox(
        height: 48,
        child: Row(
          children: <Widget>[
            IconButton.filledTonal(
              tooltip: '打开菜单',
              onPressed: onMenu,
              icon: const Icon(Icons.menu_rounded),
              style: IconButton.styleFrom(
                backgroundColor: scheme.surfaceContainerHighest,
                foregroundColor: scheme.onSurface,
              ),
            ),
            const SizedBox(width: 10),
            Expanded(
              child: Text(
                title,
                maxLines: 1,
                overflow: TextOverflow.ellipsis,
                style: Theme.of(context).textTheme.titleMedium?.copyWith(
                      fontWeight: FontWeight.w600,
                    ),
              ),
            ),
            IconButton(
              tooltip: '新建对话',
              onPressed: onNewChat,
              icon: const Icon(Icons.edit_outlined),
            ),
          ],
        ),
      ),
    );
  }
}

class ChatHome extends StatelessWidget {
  const ChatHome({
    required this.messages,
    required this.controller,
    required this.onPrompt,
    super.key,
  });

  final List<_ChatMessage> messages;
  final ScrollController controller;
  final ValueChanged<String> onPrompt;

  @override
  Widget build(BuildContext context) {
    if (messages.isNotEmpty) {
      return ListView.builder(
        controller: controller,
        padding: const EdgeInsets.fromLTRB(18, 20, 18, 28),
        itemCount: messages.length,
        itemBuilder: (context, index) {
          final message = messages[index];
          return _MessageBubble(message: message);
        },
      );
    }

    final scheme = Theme.of(context).colorScheme;
    return ListView(
      padding: const EdgeInsets.fromLTRB(24, 36, 24, 28),
      children: <Widget>[
        const SizedBox(height: 28),
        Center(
          child: Container(
            width: 64,
            height: 64,
            decoration: BoxDecoration(
              color: scheme.surfaceContainerHighest,
              shape: BoxShape.circle,
            ),
            child: Icon(
              Icons.school_outlined,
              size: 31,
              color: scheme.onSurface,
            ),
          ),
        ),
        const SizedBox(height: 22),
        Text(
          '今天想先处理什么？',
          textAlign: TextAlign.center,
          style: Theme.of(context).textTheme.headlineSmall?.copyWith(
                fontWeight: FontWeight.w600,
                letterSpacing: -0.4,
              ),
        ),
        const SizedBox(height: 9),
        Text(
          '学习安排、校园信息，都可以从这里开始。',
          textAlign: TextAlign.center,
          style: Theme.of(context).textTheme.bodyMedium?.copyWith(
                color: scheme.onSurfaceVariant,
              ),
        ),
        const SizedBox(height: 32),
        Text(
          '常用功能',
          style: Theme.of(context).textTheme.labelLarge?.copyWith(
                color: scheme.onSurfaceVariant,
                fontWeight: FontWeight.w600,
              ),
        ),
        const SizedBox(height: 12),
        _PromptTile(
          icon: Icons.calendar_month_outlined,
          title: '看看今天的课程',
          subtitle: '快速进入课程表',
          onTap: () => onPrompt('帮我查看今天的课程安排'),
        ),
        _PromptTile(
          icon: Icons.meeting_room_outlined,
          title: '找一间空闲教室',
          subtitle: '按校区和时间查找自习空间',
          onTap: () => onPrompt('我想找一间空闲教室'),
        ),
        _PromptTile(
          icon: Icons.assignment_outlined,
          title: '整理待办作业',
          subtitle: '查看课程作业与截止时间',
          onTap: () => onPrompt('帮我整理待完成的课程作业'),
        ),
        _PromptTile(
          icon: Icons.map_outlined,
          title: '校园生活服务',
          subtitle: '地图、班车与常用服务入口',
          onTap: () => onPrompt('介绍一下校园生活服务'),
        ),
        const SizedBox(height: 18),
        Center(
          child: Text(
            'Flutter 预览版 · 尚未连接实时校园数据',
            style: Theme.of(context).textTheme.labelSmall?.copyWith(
                  color: scheme.onSurfaceVariant,
                ),
          ),
        ),
      ],
    );
  }
}

class _PromptTile extends StatelessWidget {
  const _PromptTile({
    required this.icon,
    required this.title,
    required this.subtitle,
    required this.onTap,
  });

  final IconData icon;
  final String title;
  final String subtitle;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return Card(
      margin: const EdgeInsets.only(bottom: 9),
      child: InkWell(
        borderRadius: BorderRadius.circular(18),
        onTap: onTap,
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: 15, vertical: 14),
          child: Row(
            children: <Widget>[
              Icon(icon, size: 22, color: scheme.onSurfaceVariant),
              const SizedBox(width: 14),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: <Widget>[
                    Text(
                      title,
                      style: const TextStyle(fontWeight: FontWeight.w600),
                    ),
                    const SizedBox(height: 3),
                    Text(
                      subtitle,
                      style: Theme.of(context).textTheme.bodySmall?.copyWith(
                            color: scheme.onSurfaceVariant,
                          ),
                    ),
                  ],
                ),
              ),
              Icon(
                Icons.arrow_forward_ios_rounded,
                size: 15,
                color: scheme.onSurfaceVariant,
              ),
            ],
          ),
        ),
      ),
    );
  }
}

class _MessageBubble extends StatelessWidget {
  const _MessageBubble({required this.message});

  final _ChatMessage message;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final isUser = message.fromUser;
    return Align(
      alignment: isUser ? Alignment.centerRight : Alignment.centerLeft,
      child: Container(
        constraints: BoxConstraints(
          maxWidth: MediaQuery.sizeOf(context).width * 0.84,
        ),
        margin: const EdgeInsets.only(bottom: 18),
        padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 13),
        decoration: BoxDecoration(
          color: isUser ? scheme.surfaceContainerHighest : Colors.transparent,
          borderRadius: BorderRadius.circular(20),
        ),
        child: SelectionArea(
          child: Text(
            message.text,
            style: Theme.of(context).textTheme.bodyLarge?.copyWith(height: 1.55),
          ),
        ),
      ),
    );
  }
}

class _Composer extends StatelessWidget {
  const _Composer({
    required this.controller,
    required this.onSend,
    required this.onAttach,
  });

  final TextEditingController controller;
  final VoidCallback onSend;
  final VoidCallback onAttach;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return Padding(
      padding: const EdgeInsets.fromLTRB(12, 8, 12, 8),
      child: Container(
        decoration: BoxDecoration(
          color: scheme.surface,
          borderRadius: BorderRadius.circular(27),
          border: Border.all(color: scheme.outline.withValues(alpha: 0.7)),
          boxShadow: <BoxShadow>[
            BoxShadow(
              color: Colors.black.withValues(
                alpha: Theme.of(context).brightness == Brightness.dark
                    ? 0.08
                    : 0.035,
              ),
              blurRadius: 18,
              offset: const Offset(0, 4),
            ),
          ],
        ),
        child: Padding(
          padding: const EdgeInsets.fromLTRB(7, 7, 7, 7),
          child: Row(
            crossAxisAlignment: CrossAxisAlignment.end,
            children: <Widget>[
              IconButton(
                tooltip: '添加附件',
                onPressed: onAttach,
                icon: const Icon(Icons.add_rounded),
              ),
              Expanded(
                child: Padding(
                  padding: const EdgeInsets.only(bottom: 9, top: 8),
                  child: TextField(
                    controller: controller,
                    minLines: 1,
                    maxLines: 5,
                    textCapitalization: TextCapitalization.sentences,
                    decoration: const InputDecoration(
                      hintText: '向 Campus Assistant 提问',
                      isDense: true,
                      contentPadding: EdgeInsets.zero,
                    ),
                    onSubmitted: (_) => onSend(),
                  ),
                ),
              ),
              const SizedBox(width: 6),
              ValueListenableBuilder<TextEditingValue>(
                valueListenable: controller,
                builder: (context, value, child) {
                  final enabled = value.text.trim().isNotEmpty;
                  return IconButton.filled(
                    tooltip: '发送',
                    onPressed: enabled ? onSend : null,
                    icon: const Icon(Icons.arrow_upward_rounded),
                  );
                },
              ),
            ],
          ),
        ),
      ),
    );
  }
}

class _NavigationPanel extends StatefulWidget {
  const _NavigationPanel({
    required this.onNavigate,
    required this.onNewChat,
    required this.onBlankTap,
    required this.onSettings,
  });

  final ValueChanged<String> onNavigate;
  final VoidCallback onNewChat;
  final VoidCallback onBlankTap;
  final VoidCallback onSettings;

  @override
  State<_NavigationPanel> createState() => _NavigationPanelState();
}

class _NavigationPanelState extends State<_NavigationPanel> {
  final _searchController = TextEditingController();
  String _query = '';

  @override
  void dispose() {
    _searchController.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final matches = _destinations
        .where((item) =>
            item.title.toLowerCase().contains(_query.trim().toLowerCase()))
        .toList();

    return GestureDetector(
      behavior: HitTestBehavior.opaque,
      onTap: widget.onBlankTap,
      child: Material(
        color: scheme.surface,
        child: SafeArea(
          child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: <Widget>[
            Padding(
              padding: const EdgeInsets.fromLTRB(20, 18, 18, 14),
              child: Row(
                children: <Widget>[
                  Container(
                    width: 42,
                    height: 42,
                    decoration: BoxDecoration(
                      color: scheme.surfaceContainerHighest,
                      shape: BoxShape.circle,
                    ),
                    child: Icon(Icons.school_outlined, color: scheme.onSurface),
                  ),
                  const SizedBox(width: 12),
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: <Widget>[
                        Text(
                          'Campus Assistant',
                          style: Theme.of(context)
                              .textTheme
                              .titleMedium
                              ?.copyWith(fontWeight: FontWeight.w700),
                        ),
                        Text(
                          '校园学习与生活助手',
                          style:
                              Theme.of(context).textTheme.bodySmall?.copyWith(
                                    color: scheme.onSurfaceVariant,
                                  ),
                        ),
                      ],
                    ),
                  ),
                ],
              ),
            ),
            Padding(
              padding: const EdgeInsets.symmetric(horizontal: 14),
              child: OutlinedButton.icon(
                onPressed: widget.onNewChat,
                icon: const Icon(Icons.edit_outlined, size: 19),
                label: const Text('新建对话'),
                style: OutlinedButton.styleFrom(
                  alignment: Alignment.centerLeft,
                  padding: const EdgeInsets.symmetric(
                    horizontal: 15,
                    vertical: 14,
                  ),
                  shape: RoundedRectangleBorder(
                    borderRadius: BorderRadius.circular(15),
                  ),
                ),
              ),
            ),
            Padding(
              padding: const EdgeInsets.fromLTRB(14, 14, 14, 8),
              child: TextField(
                controller: _searchController,
                onChanged: (value) => setState(() => _query = value),
                decoration: InputDecoration(
                  hintText: '搜索功能',
                  prefixIcon: const Icon(Icons.search_rounded),
                  suffixIcon: _query.isEmpty
                      ? null
                      : IconButton(
                          tooltip: '清除搜索',
                          onPressed: () {
                            _searchController.clear();
                            setState(() => _query = '');
                          },
                          icon: const Icon(Icons.close_rounded),
                        ),
                  filled: true,
                  fillColor: scheme.surfaceContainerHighest,
                  border: OutlineInputBorder(
                    borderRadius: BorderRadius.circular(15),
                    borderSide: BorderSide.none,
                  ),
                  contentPadding: const EdgeInsets.symmetric(vertical: 2),
                ),
              ),
            ),
            Padding(
              padding: const EdgeInsets.fromLTRB(20, 8, 20, 8),
              child: Text(
                '校园与学习',
                style: Theme.of(context).textTheme.labelMedium?.copyWith(
                      color: scheme.onSurfaceVariant,
                      fontWeight: FontWeight.w600,
                    ),
              ),
            ),
            Expanded(
              child: ListView(
                padding: const EdgeInsets.symmetric(horizontal: 10),
                children: <Widget>[
                  for (final item in matches)
                    Padding(
                      padding: const EdgeInsets.symmetric(
                        horizontal: 13,
                        vertical: 7,
                      ),
                      child: Row(
                        crossAxisAlignment: CrossAxisAlignment.center,
                        children: <Widget>[
                          SizedBox(
                            width: 42,
                            child: Icon(
                              item.icon,
                              size: 21,
                              color: scheme.onSurfaceVariant,
                            ),
                          ),
                          InkWell(
                            borderRadius: BorderRadius.circular(10),
                            onTap: () => widget.onNavigate(item.id),
                            child: Padding(
                              padding: const EdgeInsets.symmetric(
                                horizontal: 7,
                                vertical: 7,
                              ),
                              child: Column(
                                crossAxisAlignment: CrossAxisAlignment.start,
                                children: <Widget>[
                                  Text(item.title),
                                  const SizedBox(height: 2),
                                  Text(
                                    item.description,
                                    style: Theme.of(context)
                                        .textTheme
                                        .bodySmall
                                        ?.copyWith(
                                          color: scheme.onSurfaceVariant,
                                        ),
                                  ),
                                ],
                              ),
                            ),
                          ),
                        ],
                      ),
                    ),
                ],
              ),
            ),
            const Divider(height: 1),
            Padding(
              padding: const EdgeInsets.fromLTRB(10, 8, 10, 10),
              child: ListTile(
                shape: RoundedRectangleBorder(
                  borderRadius: BorderRadius.circular(13),
                ),
                leading: const Icon(Icons.settings_outlined),
                title: const Text('设置'),
                onTap: widget.onSettings,
              ),
            ),
          ],
          ),
        ),
      ),
    );
  }
}

class FeaturePage extends StatelessWidget {
  const FeaturePage({
    required this.destination,
    required this.campus,
    required this.onAction,
    required this.onOpenSettings,
    super.key,
  });

  final _Destination destination;
  final String campus;
  final VoidCallback onAction;
  final VoidCallback onOpenSettings;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final details = _featureDetails[destination.id]!;
    return ListView(
      padding: const EdgeInsets.fromLTRB(20, 22, 20, 30),
      children: <Widget>[
        Container(
          width: 58,
          height: 58,
          alignment: Alignment.center,
          decoration: BoxDecoration(
            color: scheme.surfaceContainerHighest,
            borderRadius: BorderRadius.circular(19),
          ),
          child: Icon(destination.icon, size: 29),
        ),
        const SizedBox(height: 18),
        Text(
          destination.title,
          style: Theme.of(context).textTheme.headlineSmall?.copyWith(
                fontWeight: FontWeight.w700,
              ),
        ),
        const SizedBox(height: 7),
        Text(
          details.subtitle,
          style: Theme.of(context).textTheme.bodyMedium?.copyWith(
                color: scheme.onSurfaceVariant,
              ),
        ),
        const SizedBox(height: 22),
        Container(
          padding: const EdgeInsets.all(17),
          decoration: BoxDecoration(
            color: scheme.surface,
            borderRadius: BorderRadius.circular(20),
            border: Border.all(color: scheme.outline),
          ),
          child: Row(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: <Widget>[
              Icon(Icons.info_outline, color: scheme.onSurfaceVariant),
              const SizedBox(width: 12),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: <Widget>[
                    const Text(
                      'Flutter 预览模式',
                      style: TextStyle(fontWeight: FontWeight.w600),
                    ),
                    const SizedBox(height: 5),
                    Text(
                      details.notice,
                      style: Theme.of(context).textTheme.bodySmall?.copyWith(
                            color: scheme.onSurfaceVariant,
                            height: 1.5,
                          ),
                    ),
                  ],
                ),
              ),
            ],
          ),
        ),
        const SizedBox(height: 18),
        Text(
          details.body,
          style: Theme.of(context).textTheme.bodyLarge?.copyWith(height: 1.6),
        ),
        const SizedBox(height: 22),
        if (destination.id == 'rooms' || destination.id == 'map')
          _CampusSelector(campus: campus, onAction: onOpenSettings),
        const SizedBox(height: 16),
        Card(
          child: Padding(
            padding: const EdgeInsets.all(17),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: <Widget>[
                Text(
                  details.cardTitle,
                  style: Theme.of(context).textTheme.titleSmall?.copyWith(
                        fontWeight: FontWeight.w700,
                      ),
                ),
                const SizedBox(height: 8),
                Text(
                  details.cardBody,
                  style: Theme.of(context).textTheme.bodyMedium?.copyWith(
                        color: scheme.onSurfaceVariant,
                        height: 1.5,
                      ),
                ),
                const SizedBox(height: 14),
                OutlinedButton.icon(
                  onPressed: onAction,
                  icon: const Icon(Icons.construction_outlined, size: 18),
                  label: const Text('查看接入状态'),
                ),
              ],
            ),
          ),
        ),
      ],
    );
  }
}

class _CampusSelector extends StatelessWidget {
  const _CampusSelector({required this.campus, required this.onAction});

  final String campus;
  final VoidCallback onAction;

  @override
  Widget build(BuildContext context) {
    return Row(
      children: <Widget>[
        const Icon(Icons.location_on_outlined, size: 19),
        const SizedBox(width: 8),
        Text('当前校区：$campus'),
        const Spacer(),
        TextButton(onPressed: onAction, child: const Text('校区设置')),
      ],
    );
  }
}

class _FeatureDetails {
  const _FeatureDetails({
    required this.subtitle,
    required this.notice,
    required this.body,
    required this.cardTitle,
    required this.cardBody,
  });

  final String subtitle;
  final String notice;
  final String body;
  final String cardTitle;
  final String cardBody;
}

const _featureDetails = <String, _FeatureDetails>{
  'schedule': _FeatureDetails(
    subtitle: '把每周课程安排放在触手可及的位置。',
    notice: '尚未连接教务系统，也没有导入个人课表，因此不会显示虚构课程。',
    body: '后续将支持周视图、课程详情、上课地点以及课程变动记录。',
    cardTitle: '课程数据',
    cardBody: '连接学校教务系统或导入旧版备份后，才会展示真实课程。',
  ),
  'grades': _FeatureDetails(
    subtitle: '集中查看学期成绩与学习表现。',
    notice: '当前没有导入成绩数据，页面仅展示交互和视觉结构。',
    body: '后续将支持学期切换、课程成绩、学分与绩点汇总。',
    cardTitle: '成绩数据',
    cardBody: '成绩属于个人信息，接入时会采用明确授权与本地安全存储。',
  ),
  'exams': _FeatureDetails(
    subtitle: '考试时间、地点与安排集中呈现。',
    notice: '当前没有考试记录，不会生成示例考试时间或考场。',
    body: '后续将支持考试日程、考场信息与临近考试提醒。',
    cardTitle: '考试安排',
    cardBody: '连接学校数据源后展示真实考试安排。',
  ),
  'assignments': _FeatureDetails(
    subtitle: '让课程作业与截止日期更清晰。',
    notice: '当前未连接教学平台，不会展示虚构作业。',
    body: '后续将支持作业列表、截止时间、提交状态与课程筛选。',
    cardTitle: '作业管理',
    cardBody: '教学平台认证与作业同步尚未接入。',
  ),
  'rooms': _FeatureDetails(
    subtitle: '按校区与时段寻找适合自习的空间。',
    notice: '当前没有实时空闲教室接口，搜索结果不会冒充实时数据。',
    body: '后续将支持校区、教学楼、节次和日期筛选。',
    cardTitle: '空闲教室',
    cardBody: '实时查询需接入学校官方教室数据服务。',
  ),
  'map': _FeatureDetails(
    subtitle: '快速定位教学楼、图书馆与校园服务点。',
    notice: 'Flutter 预览工程暂未迁入地图图片与地点数据库。',
    body: '后续将支持校区切换、地图缩放、地点检索与路线提示。',
    cardTitle: '校园地图',
    cardBody: '地图数据将从原生版本的校区资料迁移，并保留来源说明。',
  ),
  'bus': _FeatureDetails(
    subtitle: '查看两校区之间的班车信息。',
    notice: '班车资料可能随学校通知调整，本预览版不提供未经核验的时刻表。',
    body: '后续将支持按日期查看班次、候车点和官方通知入口。',
    cardTitle: '班车资料',
    cardBody: '正式接入前以学校后勤部门最新通知为准。',
  ),
  'services': _FeatureDetails(
    subtitle: '把常用校园入口整理在一起。',
    notice: '当前仅展示功能入口布局，未集成统一认证或网页跳转。',
    body: '后续将整理图书馆、教学云、教务系统、后勤与校园通知等服务。',
    cardTitle: '校园服务',
    cardBody: '需要登录的服务将通过官方认证流程接入，不绕过访问控制。',
  ),
};

class SettingsPage extends StatefulWidget {
  const SettingsPage({
    required this.themeMode,
    required this.onThemeChanged,
    required this.campus,
    required this.onCampusChanged,
    required this.onBack,
    required this.onPreviewAction,
    super.key,
  });

  final ThemeMode themeMode;
  final ValueChanged<ThemeMode> onThemeChanged;
  final String campus;
  final ValueChanged<String> onCampusChanged;
  final VoidCallback onBack;
  final VoidCallback onPreviewAction;

  @override
  State<SettingsPage> createState() => _SettingsPageState();
}

class _SettingsPageState extends State<SettingsPage> {
  final _searchController = TextEditingController();
  final _searchFocus = FocusNode();
  bool _searching = false;
  String _query = '';

  @override
  void dispose() {
    _searchController.dispose();
    _searchFocus.dispose();
    super.dispose();
  }

  void _openSearch() {
    setState(() => _searching = true);
    WidgetsBinding.instance.addPostFrameCallback((_) {
      if (mounted) _searchFocus.requestFocus();
    });
  }

  void _closeSearch() {
    if (!_searching) return;
    setState(() {
      _searching = false;
      _query = '';
      _searchController.clear();
    });
    _searchFocus.unfocus();
  }

  bool _matches(String value) =>
      _query.trim().isEmpty || value.toLowerCase().contains(_query.trim().toLowerCase());

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return Column(
      children: <Widget>[
        Padding(
          padding: const EdgeInsets.fromLTRB(12, 5, 12, 8),
          child: SizedBox(
            height: 48,
            child: Row(
              children: <Widget>[
                IconButton.filledTonal(
                  tooltip: '返回',
                  onPressed: _searching ? _closeSearch : widget.onBack,
                  icon: const Icon(Icons.arrow_back_rounded),
                ),
                const SizedBox(width: 10),
                Expanded(
                  child: Text(
                    _searching ? '搜索设置' : '设置',
                    style: Theme.of(context).textTheme.titleLarge?.copyWith(
                          fontWeight: FontWeight.w700,
                        ),
                  ),
                ),
                IconButton(
                  tooltip: '搜索设置',
                  onPressed: _openSearch,
                  icon: const Icon(Icons.search_rounded),
                ),
                AnimatedContainer(
                  duration: const Duration(milliseconds: 260),
                  curve: Curves.easeOutCubic,
                  width: _searching ? 48 : 0,
                  height: 48,
                  child: AnimatedOpacity(
                    duration: const Duration(milliseconds: 180),
                    opacity: _searching ? 1 : 0,
                    child: IconButton.filledTonal(
                      tooltip: '关闭搜索',
                      onPressed: _closeSearch,
                      icon: const Icon(Icons.close_rounded),
                    ),
                  ),
                ),
              ],
            ),
          ),
        ),
        if (_searching)
          Padding(
            padding: const EdgeInsets.fromLTRB(16, 0, 16, 12),
            child: TextField(
              controller: _searchController,
              focusNode: _searchFocus,
              onChanged: (value) => setState(() => _query = value),
              decoration: InputDecoration(
                hintText: '搜索设置',
                prefixIcon: const Icon(Icons.search_rounded),
                filled: true,
                fillColor: scheme.surfaceContainerHighest,
                border: OutlineInputBorder(
                  borderRadius: BorderRadius.circular(17),
                  borderSide: BorderSide.none,
                ),
              ),
            ),
          ),
        Expanded(
          child: ListView(
            padding: const EdgeInsets.fromLTRB(16, 12, 16, 26),
            children: <Widget>[
              if (_matches('外观 主题 深色 浅色 系统'))
                _SettingsCard(
                  title: '外观',
                  subtitle: '选择应用的显示主题',
                  child: Wrap(
                    spacing: 8,
                    children: <Widget>[
                      _ThemeChip(
                        title: '跟随系统',
                        selected: widget.themeMode == ThemeMode.system,
                        onTap: () => widget.onThemeChanged(ThemeMode.system),
                      ),
                      _ThemeChip(
                        title: '浅色',
                        selected: widget.themeMode == ThemeMode.light,
                        onTap: () => widget.onThemeChanged(ThemeMode.light),
                      ),
                      _ThemeChip(
                        title: '深色',
                        selected: widget.themeMode == ThemeMode.dark,
                        onTap: () => widget.onThemeChanged(ThemeMode.dark),
                      ),
                    ],
                  ),
                ),
              if (_matches('校区 常用校区 沙河 西土城'))
                _SettingsCard(
                  title: '常用校区',
                  subtitle: '用于校园功能的默认校区',
                  child: DropdownButtonFormField<String>(
                    initialValue: widget.campus,
                    decoration: const InputDecoration(
                      border: OutlineInputBorder(),
                      contentPadding:
                          EdgeInsets.symmetric(horizontal: 13, vertical: 10),
                    ),
                    items: const <DropdownMenuItem<String>>[
                      DropdownMenuItem(
                        value: '沙河校区',
                        child: Text('沙河校区'),
                      ),
                      DropdownMenuItem(
                        value: '西土城路校区',
                        child: Text('西土城路校区'),
                      ),
                    ],
                    onChanged: (value) {
                      if (value != null) widget.onCampusChanged(value);
                    },
                  ),
                ),
              if (_matches('账户 登录 认证 学校'))
                _SettingsCard(
                  title: '账户与认证',
                  subtitle: '学校统一身份认证尚未接入',
                  child: OutlinedButton.icon(
                    onPressed: widget.onPreviewAction,
                    icon: const Icon(Icons.lock_outline),
                    label: const Text('查看接入状态'),
                  ),
                ),
              if (_matches('数据管理 备份 导入 导出'))
                _SettingsCard(
                  title: '数据管理',
                  subtitle: '备份导入与导出功能将在后续版本迁移',
                  child: OutlinedButton.icon(
                    onPressed: widget.onPreviewAction,
                    icon: const Icon(Icons.folder_outlined),
                    label: const Text('预览数据管理'),
                  ),
                ),
              if (_matches('关于 版本 Campus Assistant'))
                _SettingsCard(
                  title: '关于',
                  subtitle: 'Campus Assistant · Flutter Preview 0.1.0',
                  child: const Text(
                    '独立 Flutter 预览工程。使用原生 Flutter Widget 绘制界面，'
                    '不使用 WebView。当前不包含真实登录、云同步或实时教务数据。',
                  ),
                ),
              if (!_matches('外观 主题 深色 浅色 系统') &&
                  !_matches('校区 常用校区 沙河 西土城') &&
                  !_matches('账户 登录 认证 学校') &&
                  !_matches('数据管理 备份 导入 导出') &&
                  !_matches('关于 版本 Campus Assistant'))
                Padding(
                  padding: const EdgeInsets.all(24),
                  child: Text(
                    '没有找到匹配的设置',
                    textAlign: TextAlign.center,
                    style: TextStyle(color: scheme.onSurfaceVariant),
                  ),
                ),
            ],
          ),
        ),
      ],
    );
  }
}

class _SettingsCard extends StatelessWidget {
  const _SettingsCard({
    required this.title,
    required this.subtitle,
    required this.child,
  });

  final String title;
  final String subtitle;
  final Widget child;

  @override
  Widget build(BuildContext context) {
    return Card(
      margin: const EdgeInsets.only(bottom: 14),
      child: Padding(
        padding: const EdgeInsets.all(17),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: <Widget>[
            Text(title, style: const TextStyle(fontWeight: FontWeight.w700)),
            const SizedBox(height: 4),
            Text(
              subtitle,
              style: Theme.of(context).textTheme.bodySmall?.copyWith(
                    color: Theme.of(context).colorScheme.onSurfaceVariant,
                  ),
            ),
            const SizedBox(height: 14),
            child,
          ],
        ),
      ),
    );
  }
}

class _ThemeChip extends StatelessWidget {
  const _ThemeChip({
    required this.title,
    required this.selected,
    required this.onTap,
  });

  final String title;
  final bool selected;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    return ChoiceChip(
      label: Text(title),
      selected: selected,
      onSelected: (_) => onTap(),
    );
  }
}
