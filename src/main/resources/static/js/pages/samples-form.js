/*
 * 폼 컴포넌트 견본 (/samples/form) — <body data-page="samples-form">.
 * "브라우저 검증 끄기" 체크 → 서버 검증 결과를 바로 볼 수 있게 form 의 noValidate 전환.
 */
XiperPage.define('samples-form', {
    elements: { form: '#sampleForm' },

    events: {
        'change #skipBrowserValidation': 'toggleBrowserValidation'
    },

    actions: {
        toggleBrowserValidation(event, checkbox) {
            this.el.form.noValidate = checkbox.checked;
        }
    }
});
