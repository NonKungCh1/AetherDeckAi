!include "nsDialogs.nsh"
!include "LogicLib.nsh"
!include "WinMessages.nsh"

!ifndef BUILD_UNINSTALLER
  ; Ensure Page 1 Language Selector ALWAYS appears (never skipped by cached registry value)
  !macro customHeader
    !ifndef MUI_LANGDLL_ALWAYSSHOW
      !define MUI_LANGDLL_ALWAYSSHOW
    !endif
  !macroend

  ; Set MUI2 header title (ctrl 1037) and subtitle (ctrl 1038) without requiring MUI_HEADER_TEXT
  ; macro to be defined before electron-builder includes this file.
  !macro AetherSetHeaderText TITLE_TEXT SUB_TEXT
    GetDlgItem $0 $HWNDPARENT 1037
    ${If} $0 != 0
      SendMessage $0 ${WM_SETTEXT} 0 "STR:${TITLE_TEXT}"
    ${EndIf}
    GetDlgItem $0 $HWNDPARENT 1038
    ${If} $0 != 0
      SendMessage $0 ${WM_SETTEXT} 0 "STR:${SUB_TEXT}"
    ${EndIf}
  !macroend

  Var AetherPermDialog
  Var AetherPermCheck
  Var AetherPermAccepted

  Var AetherShortcutDialog
  Var AetherDesktopCheck
  Var AetherStartMenuCheck
  Var AetherCreateDesktop
  Var AetherCreateStartMenu

  ; Use explicit Windows LCIDs (1054 = Thai, 1033 = English) so strings work in any include order
  LangString AETHER_PERM_TITLE 1054 "อนุญาตให้ติดตั้งโปรแกรม"
  LangString AETHER_PERM_TITLE 1033 "Installation Permission"
  LangString AETHER_PERM_SUB 1054 "หน้าที่ 3/6 - กรุณาตรวจสอบรายละเอียดและกดอนุญาตก่อนติดตั้ง AetherDeckAi Desktop"
  LangString AETHER_PERM_SUB 1033 "Step 3/6 - Please review details and allow installing AetherDeckAi Desktop"
  LangString AETHER_PERM_BODY 1054 "AetherDeckAi Desktop (1.0.2-bata) โดย NonKungCh$\r$\n$\r$\n- ติดตั้งเป็นโปรแกรม Native Desktop (ไม่ใช่ WebApp)$\r$\n- บันทึกการตั้งค่า แชท บัญชี MCP และ Skill ไว้ใน %USERPROFILE%\.aetherdeck$\r$\n- เปิด API Bridge ภายในเครื่องพอร์ต 4789 สำหรับเชื่อมกับแอปมือถือและส่วนเสริมเบราว์เซอร์ (ต้องใช้ Pairing Token)$\r$\n- ถอนการติดตั้งได้ทุกเมื่อผ่าน Windows Settings > Apps$\r$\n$\r$\nกรุณาติ๊กช่องด้านล่างเพื่ออนุญาตให้ติดตั้งโปรแกรมลงในเครื่องนี้"
  LangString AETHER_PERM_BODY 1033 "AetherDeckAi Desktop (1.0.2-bata) by NonKungCh$\r$\n$\r$\n- Installs as a native Desktop application (not a WebApp)$\r$\n- Stores settings, conversations, account, MCP, and Skills in %USERPROFILE%\.aetherdeck$\r$\n- Runs a local JSON API bridge on port 4789 for mobile & browser extension pairing (protected by Pairing Token)$\r$\n- Can be uninstalled anytime via Windows Settings > Apps$\r$\n$\r$\nPlease check the box below to allow installing this program on your computer."
  LangString AETHER_PERM_CHECK 1054 "ข้าพเจ้าอนุญาตและยินยอมให้ติดตั้ง AetherDeckAi Desktop ลงในเครื่องนี้"
  LangString AETHER_PERM_CHECK 1033 "I allow and consent to installing AetherDeckAi Desktop on this computer"
  LangString AETHER_PERM_WARN 1054 "กรุณาติ๊กช่องอนุญาตให้ติดตั้งโปรแกรมก่อนกดถัดไป"
  LangString AETHER_PERM_WARN 1033 "Please check the permission box before continuing."
  LangString AETHER_DIALOG_ERR 1054 "ไม่สามารถสร้างหน้าติดตั้งได้ กรุณาปิดแล้วเปิดตัวติดตั้งใหม่อีกครั้ง"
  LangString AETHER_DIALOG_ERR 1033 "Could not initialize installer page. Please restart Setup."

  LangString AETHER_SHORTCUT_TITLE 1054 "ตั้งค่าทางลัด (Shortcuts)"
  LangString AETHER_SHORTCUT_TITLE 1033 "Shortcut Options"
  LangString AETHER_SHORTCUT_SUB 1054 "หน้าที่ 4/6 - เลือกรายการทางลัดที่ต้องการสร้างหลังจากติดตั้งเสร็จ"
  LangString AETHER_SHORTCUT_SUB 1033 "Step 4/6 - Choose which shortcuts to create after installation"
  LangString AETHER_SHORTCUT_HINT 1054 "ติ๊กถูกหน้าทางลัดที่คุณต้องการให้ตัวติดตั้งสร้างให้:"
  LangString AETHER_SHORTCUT_HINT 1033 "Check the shortcuts you want the installer to create:"
  LangString AETHER_SHORTCUT_DESKTOP 1054 "สร้างทางลัดบนหน้าจอ Desktop"
  LangString AETHER_SHORTCUT_DESKTOP 1033 "Create a Desktop shortcut"
  LangString AETHER_SHORTCUT_START 1054 "สร้างทางลัดในเมนู Start"
  LangString AETHER_SHORTCUT_START 1033 "Create a Start Menu shortcut"

  !macro customInit
    StrCpy $AetherPermAccepted "0"
    StrCpy $AetherCreateDesktop "1"
    StrCpy $AetherCreateStartMenu "1"
  !macroend

  !macro customPageAfterChangeDir
    Page custom AetherPermissionPageCreate AetherPermissionPageLeave
    Page custom AetherShortcutsPageCreate AetherShortcutsPageLeave
  !macroend

  Function AetherPermissionPageCreate
    IfSilent 0 aether_perm_show
      Abort
    aether_perm_show:
    !insertmacro AetherSetHeaderText "$(AETHER_PERM_TITLE)" "$(AETHER_PERM_SUB)"
    nsDialogs::Create 1018
    Pop $AetherPermDialog
    ${If} $AetherPermDialog == error
      MessageBox MB_ICONSTOP|MB_OK "$(AETHER_DIALOG_ERR)"
      Abort
    ${EndIf}

    nsDialogs::CreateControl "EDIT" "${__NSD_Text_STYLE}|${WS_VSCROLL}|${ES_MULTILINE}|${ES_READONLY}" "${__NSD_Text_EXSTYLE}" 0 0 100% 106u "$(AETHER_PERM_BODY)"
    Pop $0

    ${NSD_CreateCheckbox} 0 114u 100% 18u "$(AETHER_PERM_CHECK)"
    Pop $AetherPermCheck
    ${If} $AetherPermAccepted == "1"
      ${NSD_Check} $AetherPermCheck
    ${EndIf}

    nsDialogs::Show
  FunctionEnd

  Function AetherPermissionPageLeave
    IfSilent 0 aether_perm_check
      Return
    aether_perm_check:
    ${NSD_GetState} $AetherPermCheck $0
    ${If} $0 == ${BST_CHECKED}
      StrCpy $AetherPermAccepted "1"
    ${Else}
      StrCpy $AetherPermAccepted "0"
      MessageBox MB_ICONEXCLAMATION|MB_OK "$(AETHER_PERM_WARN)"
      Abort
    ${EndIf}
  FunctionEnd

  Function AetherShortcutsPageCreate
    IfSilent 0 aether_sc_show
      Abort
    aether_sc_show:
    !insertmacro AetherSetHeaderText "$(AETHER_SHORTCUT_TITLE)" "$(AETHER_SHORTCUT_SUB)"
    nsDialogs::Create 1018
    Pop $AetherShortcutDialog
    ${If} $AetherShortcutDialog == error
      MessageBox MB_ICONSTOP|MB_OK "$(AETHER_DIALOG_ERR)"
      Abort
    ${EndIf}

    ${NSD_CreateLabel} 0 4u 100% 16u "$(AETHER_SHORTCUT_HINT)"
    Pop $0

    ${NSD_CreateCheckbox} 12u 30u 95% 18u "$(AETHER_SHORTCUT_DESKTOP)"
    Pop $AetherDesktopCheck
    ${If} $AetherCreateDesktop == "1"
      ${NSD_Check} $AetherDesktopCheck
    ${EndIf}

    ${NSD_CreateCheckbox} 12u 54u 95% 18u "$(AETHER_SHORTCUT_START)"
    Pop $AetherStartMenuCheck
    ${If} $AetherCreateStartMenu == "1"
      ${NSD_Check} $AetherStartMenuCheck
    ${EndIf}

    nsDialogs::Show
  FunctionEnd

  Function AetherShortcutsPageLeave
    IfSilent 0 aether_sc_save
      Return
    aether_sc_save:
    ${NSD_GetState} $AetherDesktopCheck $0
    ${If} $0 == ${BST_CHECKED}
      StrCpy $AetherCreateDesktop "1"
    ${Else}
      StrCpy $AetherCreateDesktop "0"
    ${EndIf}

    ${NSD_GetState} $AetherStartMenuCheck $0
    ${If} $0 == ${BST_CHECKED}
      StrCpy $AetherCreateStartMenu "1"
    ${Else}
      StrCpy $AetherCreateStartMenu "0"
    ${EndIf}
  FunctionEnd

  !macro customInstall
    SetOutPath "$INSTDIR"
    ${If} ${FileExists} "$INSTDIR\${APP_EXECUTABLE_FILENAME}"
      ${If} $AetherCreateDesktop == "1"
        CreateShortCut "$DESKTOP\${PRODUCT_NAME}.lnk" "$INSTDIR\${APP_EXECUTABLE_FILENAME}" "" "$INSTDIR\${APP_EXECUTABLE_FILENAME}" 0
      ${EndIf}
      ${If} $AetherCreateStartMenu == "1"
        CreateDirectory "$SMPROGRAMS\${PRODUCT_NAME}"
        CreateShortCut "$SMPROGRAMS\${PRODUCT_NAME}\${PRODUCT_NAME}.lnk" "$INSTDIR\${APP_EXECUTABLE_FILENAME}" "" "$INSTDIR\${APP_EXECUTABLE_FILENAME}" 0
      ${EndIf}
    ${EndIf}
  !macroend
!endif

!ifdef BUILD_UNINSTALLER
  !macro customUnInstall
    Delete "$DESKTOP\${PRODUCT_NAME}.lnk"
    Delete "$SMPROGRAMS\${PRODUCT_NAME}\${PRODUCT_NAME}.lnk"
    RMDir "$SMPROGRAMS\${PRODUCT_NAME}"
  !macroend
!endif
