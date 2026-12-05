(() => {
    const fallback = (image) => {
        image.hidden = true;
    };

    document.querySelectorAll("img[data-fallback]").forEach((image) => {
        image.addEventListener("error", () => fallback(image));
        if (image.complete && image.naturalWidth === 0) {
            fallback(image);
        }
    });

    document.querySelectorAll(".toast[data-show]").forEach((element) => {
        bootstrap.Toast.getOrCreateInstance(element, { delay: 6000 }).show();
    });

    const showError = (message) => {
        const element = document.getElementById("form-toast");
        element.querySelector(".toast-body").textContent = message;
        bootstrap.Toast.getOrCreateInstance(element, { delay: 6000 }).show();
    };

    document.addEventListener("submit", (event) => {
        const form = event.target;
        const banning = form.hasAttribute("data-confirm-ban") && form.querySelector("input[name=ban]:checked");
        const message = form.dataset.confirm || (banning && "确定封禁被举报人吗？");
        if (message && !window.confirm(message)) {
            event.preventDefault();
        }
    });

    const imageExtensions = /\.(jpe?g|png|webp)$/i;
    document.querySelectorAll("input[type=file][data-image]").forEach((input) => {
        const preview = input.dataset.preview && document.getElementById(input.dataset.preview);
        let previousPreview;
        input.addEventListener("change", () => {
            const previousSource = preview?.dataset.original;
            if (previousPreview) {
                URL.revokeObjectURL(previousPreview);
                previousPreview = null;
            }
            const file = input.files[0];
            if (file && (!imageExtensions.test(file.name) || file.size > 2 * 1024 * 1024)) {
                input.value = "";
                showError(file.size > 2 * 1024 * 1024 ? "图片不能超过 2MB" : "请选择 JPG、PNG 或 WebP 图片");
            }
            if (preview) {
                const selected = input.files[0];
                if (selected) {
                    previousPreview = URL.createObjectURL(selected);
                }
                const source = previousPreview || previousSource;
                preview.hidden = !source;
                if (source) {
                    preview.src = source;
                } else {
                    preview.removeAttribute("src");
                }
            }
        });
    });

    document.querySelectorAll("[data-match]").forEach((confirmation) => {
        const original = document.getElementById(confirmation.dataset.match);
        const updateValidity = () => {
            confirmation.setCustomValidity(confirmation.value && original.value !== confirmation.value ? "两次输入的密码不一致" : "");
        };
        original.addEventListener("input", updateValidity);
        confirmation.addEventListener("input", updateValidity);
    });
})();
